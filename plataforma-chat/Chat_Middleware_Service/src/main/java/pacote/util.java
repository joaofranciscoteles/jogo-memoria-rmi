package pacote;

import java.io.File;
import java.io.FileInputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.Properties;

// Configuração e referências globais do middleware.
// O arquivo-texto (envios.txt) foi eliminado: as mensagens agora ficam no banco
// MySQL do próprio middleware (Banco A para o principal, Banco B para o reserva).
public class util {

    // Threads dos serviços (ligadas/desligadas pelos botões do painel)
    public static recepcaoThreads desktopRecepcaoThread;
    public static envioThreads desktopEnvioThread;
    public static recepcaoThreads webRecepcaoThread;
    public static envioThreads webEnvioThread;
    public static recepcaoThreads terceirosRecepcaoThread;
    public static envioThreads terceirosEnvioThread;
    public static publicidadeThreads publicidadeThread;
    public static replicacaoThreads replicacaoThread;
    public static logColetorThreads logColetorThread;

    // Portas-base dos serviços separados por tipo de cliente.
    // Recepção = cliente envia mensagem (ENVIAR); Envio = cliente pede o histórico (LISTAR).
    public static final int portaRecepcaoDesktop   = 6662;
    public static final int portaEnvioDesktop      = 6661;
    public static final int portaRecepcaoWeb       = 6672;
    public static final int portaEnvioWeb          = 6671;
    public static final int portaRecepcaoTerceiros = 6682; // cliente Flutter
    public static final int portaEnvioTerceiros    = 6681;
    public static final int portaLogsColetor       = 6660;
    public static final int portaReplicacao        = 6690; // middleware <-> middleware

    // Papel deste middleware: "A" (principal) ou "B" (reserva). Vem do argumento do programa.
    public static String papel = "A";

    // Arquivo de configuração compartilhado por todos os componentes (fica ao lado do JAR)
    public static final String arquivoConfiguracao = "chat.properties";
    public static final Properties config = new Properties();

    public static final String pastaLogs = "logs/";

    // Carrega o chat.properties; se não existir, valem os padrões das constantes abaixo.
    public static void carregarConfiguracao() {
        File arquivo = new File(arquivoConfiguracao);
        if (arquivo.exists()) {
            try (InputStreamReader leitor = new InputStreamReader(new FileInputStream(arquivo), StandardCharsets.UTF_8)) {
                config.load(leitor);
            } catch (Exception e) {
                ServerErrorLogger.registrar("INTERNO", "NÃO APLICÁVEL", "INTERNO",
                    "util:carregarConfiguracao", e.getMessage());
            }
        }
    }

    public static String cfg(String chave, String padrao) {
        String valor = config.getProperty(chave);
        return (valor == null || valor.isBlank()) ? padrao : valor.trim();
    }

    public static String papelParceiro() {
        return papel.equals("A") ? "B" : "A";
    }

    public static String ipDoMiddleware(String qual) {
        return cfg("middleware." + qual.toLowerCase() + ".ip", "127.0.0.1");
    }

    // Deslocamento das portas do middleware B. Normalmente 0 (A e B em hosts diferentes);
    // só é usado para testar A e B na mesma máquina (ex.: 100 → B escuta 6762, 6761...).
    public static int deslocamento(String qual) {
        if (!qual.equals("B")) return 0;
        return Integer.parseInt(cfg("middleware.b.deslocamento", "0"));
    }

    // Porta efetiva de um serviço DESTE middleware
    public static int porta(int portaBase) {
        return portaBase + deslocamento(papel);
    }

    // Porta efetiva de um serviço do middleware PARCEIRO
    public static int portaParceiro(int portaBase) {
        return portaBase + deslocamento(papelParceiro());
    }

    public static void criarPastaLogs() {
        new File(pastaLogs).mkdirs();
    }
}
