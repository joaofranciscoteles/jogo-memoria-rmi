package pacote;

import com.google.gson.JsonObject;
import javax.swing.JOptionPane;
import java.io.FileWriter;
import java.io.IOException;
import java.net.ServerSocket;
import java.net.Socket;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

// Coletor central de erros dos clientes. Porta 6660, threads independentes.
// Recebe de qualquer tipo de cliente (desktop ou web); cada tipo tem seu arquivo.
// Protocolo: cliente envia uma linha JSON (via TLS) com formato:
//   {"tipo":"LOG","plataforma":"DESKTOP","computador":"...","ip":"...","classeMetodo":"...","mensagem":"..."}
// Virtual Threads: logs chegam em rajadas e cada conexão é curta I/O-bound.
public class logColetorThreads implements Runnable {

    private static final DateTimeFormatter FMT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");
    private static final Object lockDesktop = new Object();
    private static final Object lockWeb     = new Object();
    private static final Object lockFlutter = new Object();

    private volatile boolean paradaManual = false;
    private ServerSocket receptor;

    @Override
    public void run() {
        try {
            receptor = Seguranca.criarServidor(util.porta(util.portaLogsColetor));

            while (!paradaManual) {
                Socket cliente = receptor.accept();
                String ipOrigem = cliente.getInetAddress().getHostAddress();
                final Socket clienteAtual = cliente;
                Thread.ofVirtual().start(() -> processarLog(clienteAtual, ipOrigem));
            }
        } catch (Exception e) {
            if (!paradaManual) {
                JOptionPane.showMessageDialog(null, "Erro no coletor de logs: " + e.getMessage());
                ServerErrorLogger.registrar("INTERNO", "NÃO APLICÁVEL", "INTERNO",
                    "logColetorThreads:run", e.getMessage());
            }
        }
    }

    private void processarLog(Socket clienteAtual, String ipOrigem) {
        try (clienteAtual) {
            clienteAtual.setSoTimeout(10000);
            JsonObject log = Protocolo.ler(clienteAtual);
            if (!"LOG".equals(Protocolo.texto(log, "tipo"))) return;

            String tipo         = String.valueOf(Protocolo.texto(log, "plataforma")).trim().toUpperCase();
            String computador   = String.valueOf(Protocolo.texto(log, "computador"));
            String ip           = String.valueOf(Protocolo.texto(log, "ip"));
            String classeMetodo = String.valueOf(Protocolo.texto(log, "classeMetodo"));
            String mensagem     = String.valueOf(Protocolo.texto(log, "mensagem"));

            String arquivo;
            Object lock;
            if ("DESKTOP".equals(tipo)) {
                arquivo = util.pastaLogs + "client_desktop_errors.log";
                lock = lockDesktop;
            } else if ("FLUTTER".equals(tipo)) {
                arquivo = util.pastaLogs + "client_flutter_errors.log";
                lock = lockFlutter;
            } else {
                arquivo = util.pastaLogs + "client_web_errors.log";
                lock = lockWeb;
            }

            String entrada = LocalDateTime.now().format(FMT)
                + " | " + computador
                + " | " + ip
                + " | " + classeMetodo
                + " | " + mensagem;

            synchronized (lock) {
                try (FileWriter fw = new FileWriter(arquivo, true)) {
                    fw.write(entrada);
                    fw.write(System.lineSeparator());
                    fw.write(System.lineSeparator());
                }
            }

        } catch (Exception e) {
            if (!paradaManual) {
                ServerErrorLogger.registrar("INTERNO", "coletor-log", ipOrigem,
                    "logColetorThreads:processarLog", e.getMessage());
            }
        }
    }

    public void fecharServidor() throws IOException {
        paradaManual = true;
        try {
            if (receptor != null && !receptor.isClosed()) receptor.close();
        } catch (Exception e) {
            JOptionPane.showMessageDialog(null,
                "Erro em logColetorThreads::fecharServidor: " + e.getMessage());
        }
    }
}
