package pacote;

import java.io.FileWriter;
import java.io.IOException;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

// Registra erros dos serviços do middleware em arquivos separados por serviço.
// Escrita sincronizada por arquivo para suportar múltiplas threads sem corrupção.
public class ServerErrorLogger {

    private static final DateTimeFormatter FMT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");
    private static final Object lockDesktop  = new Object();
    private static final Object lockWeb      = new Object();
    private static final Object lockTerceiros = new Object();
    private static final Object lockInterno  = new Object();

    // Registra um erro no arquivo de log correspondente ao serviço.
    // servico: "DESKTOP", "WEB", "TERCEIROS" ou qualquer outro valor → internal log
    // clienteId: identificação do cliente causador, ou "NÃO APLICÁVEL" / "INTERNO"
    public static void registrar(String servico, String clienteId, String ip,
                                 String classeMetodo, String mensagem) {
        String arquivo;
        Object lock;

        switch (servico.toUpperCase()) {
            case "DESKTOP" -> { arquivo = util.pastaLogs + "server_middleware_desktop_errors.log"; lock = lockDesktop; }
            case "WEB"     -> { arquivo = util.pastaLogs + "server_middleware_web_errors.log";     lock = lockWeb;     }
            case "TERCEIROS" -> { arquivo = util.pastaLogs + "server_middleware_terceiros_errors.log"; lock = lockTerceiros; }
            default        -> { arquivo = util.pastaLogs + "server_middleware_internal_errors.log"; lock = lockInterno; }
        }

        String entrada = LocalDateTime.now().format(FMT)
            + " | " + servico
            + " | " + clienteId
            + " | " + ip
            + " | " + classeMetodo
            + " | " + (mensagem != null ? mensagem : "(sem mensagem)");

        synchronized (lock) {
            try (FileWriter fw = new FileWriter(arquivo, true)) {
                fw.write(entrada);
                fw.write(System.lineSeparator());
                fw.write(System.lineSeparator());
            } catch (IOException e) {
                System.err.println("[ServerErrorLogger] Falha ao gravar log: " + e.getMessage());
            }
        }
    }
}
