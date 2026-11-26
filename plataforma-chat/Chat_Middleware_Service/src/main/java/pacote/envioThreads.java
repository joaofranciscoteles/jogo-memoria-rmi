package pacote;

import com.google.gson.JsonObject;
import java.io.IOException;
import java.net.ServerSocket;
import java.net.Socket;
import javax.swing.JOptionPane;

// Envia o histórico (pedido LISTAR → resposta HISTORICO) para um tipo de cliente:
// DESKTOP (6661), WEB (6671) ou TERCEIROS/Flutter (6681).
// O histórico vem do banco, então sobrevive a reinícios dos clientes e do middleware.
public class envioThreads implements Runnable {

    private static final int LIMITE_HISTORICO = 200;

    private final String servico;
    private final int porta;
    private volatile boolean paradaManual = false;
    private ServerSocket emissor;

    public envioThreads(String servico, int portaBase) {
        this.servico = servico;
        this.porta = util.porta(portaBase);
    }

    @Override
    public void run() {
        try {
            emissor = Seguranca.criarServidor(porta);

            while (!paradaManual) {
                Socket cliente = emissor.accept();
                String ipCliente = cliente.getInetAddress().getHostAddress();
                Thread.ofVirtual().start(() -> enviarHistorico(cliente, ipCliente));
            }
        } catch (Exception e) {
            if (!paradaManual) {
                JOptionPane.showMessageDialog(null, "Erro envio " + servico + ": " + e.getMessage());
                ServerErrorLogger.registrar(servico, "INTERNO", "INTERNO",
                    "envioThreads:run", e.getMessage());
            }
        }
    }

    private void enviarHistorico(Socket clienteAtual, String ipCliente) {
        try (clienteAtual) {
            clienteAtual.setSoTimeout(10000);
            JsonObject pedido = Protocolo.ler(clienteAtual);
            JsonObject resposta;
            if ("LISTAR".equals(Protocolo.texto(pedido, "tipo"))) {
                resposta = Protocolo.novo("HISTORICO");
                resposta.add("mensagens", Banco.listarMensagens(Protocolo.texto(pedido, "remetente"), LIMITE_HISTORICO));
            } else {
                resposta = Protocolo.erro("tipo de operação não suportado nesta porta");
            }
            Protocolo.escrever(clienteAtual, resposta);
        } catch (Exception e) {
            if (!paradaManual) {
                ServerErrorLogger.registrar(servico, "cliente", ipCliente,
                    "envioThreads:enviarHistorico", e.getMessage());
            }
        }
    }

    public void fecharServidor() throws IOException {
        paradaManual = true;
        try {
            if (emissor != null && !emissor.isClosed()) emissor.close();
        } catch (Exception e) {
            JOptionPane.showMessageDialog(null,
                "Erro em envioThreads::fecharServidor: " + e.getMessage());
        }
    }
}
