package pacote;

import com.google.gson.JsonObject;
import java.io.IOException;
import java.net.ServerSocket;
import java.net.Socket;
import javax.swing.JOptionPane;

// Replicação contínua entre os dois middlewares (porta 6690).
//
// - Servidor: recebe REPLICAR do parceiro e grava no banco local (INSERT IGNORE pelo id UUID,
//   então replicar duas vezes a mesma mensagem não gera duplicata).
// - Cliente (replicar): chamado a cada mensagem recebida de um usuário, envia a mensagem ao parceiro.
// - Sincronizador: a cada 5 s reenvia as mensagens que ficaram pendentes (parceiro fora do ar).
//   A replicação é simétrica: quando o principal volta, o reserva devolve o que recebeu sozinho.
public class replicacaoThreads implements Runnable {

    private static final int TIMEOUT_MS = 2000;

    private volatile boolean paradaManual = false;
    private ServerSocket receptor;

    @Override
    public void run() {
        Thread.ofVirtual().start(this::sincronizarPendentes);
        try {
            receptor = Seguranca.criarServidor(util.porta(util.portaReplicacao));

            while (!paradaManual) {
                Socket parceiro = receptor.accept();
                String ipParceiro = parceiro.getInetAddress().getHostAddress();
                Thread.ofVirtual().start(() -> receberReplica(parceiro, ipParceiro));
            }
        } catch (Exception e) {
            if (!paradaManual) {
                JOptionPane.showMessageDialog(null, "Erro na replicação: " + e.getMessage());
                ServerErrorLogger.registrar("INTERNO", "INTERNO", "INTERNO",
                    "replicacaoThreads:run", e.getMessage());
            }
        }
    }

    private void receberReplica(Socket parceiro, String ipParceiro) {
        try (parceiro) {
            parceiro.setSoTimeout(10000);
            JsonObject pedido = Protocolo.ler(parceiro);
            JsonObject resposta;
            String tipo = Protocolo.texto(pedido, "tipo");
            if ("REPLICAR".equals(tipo) && pedido.has("mensagem")) {
                JsonObject mensagem = pedido.getAsJsonObject("mensagem");
                // replicada=true: veio do parceiro, então ele já a possui
                boolean nova = Banco.salvarMensagem(mensagem, true);
                System.out.println("[" + util.papel + "] réplica " + Protocolo.texto(mensagem, "id")
                    + (nova ? " gravada" : " já existia (ignorada)"));
                resposta = Protocolo.novo("CONFIRMACAO");
                resposta.addProperty("id", Protocolo.texto(mensagem, "id"));
            } else if ("PING".equals(tipo)) {
                resposta = Protocolo.novo("PONG");
            } else {
                resposta = Protocolo.erro("tipo de operação não suportado na replicação");
            }
            Protocolo.escrever(parceiro, resposta);
        } catch (Exception e) {
            if (!paradaManual) {
                ServerErrorLogger.registrar("INTERNO", "middleware-parceiro", ipParceiro,
                    "replicacaoThreads:receberReplica", e.getMessage());
            }
        }
    }

    // Envia uma mensagem ao parceiro. Retorna true se ele confirmou a gravação.
    public static boolean replicar(JsonObject mensagem) {
        JsonObject pedido = Protocolo.novo("REPLICAR");
        pedido.add("mensagem", mensagem);
        try (Socket socket = Seguranca.conectar(util.ipDoMiddleware(util.papelParceiro()),
                util.portaParceiro(util.portaReplicacao), TIMEOUT_MS)) {
            Protocolo.escrever(socket, pedido);
            JsonObject resposta = Protocolo.ler(socket);
            return "CONFIRMACAO".equals(Protocolo.texto(resposta, "tipo"));
        } catch (Exception e) {
            return false; // parceiro fora do ar: fica pendente para o sincronizador
        }
    }

    // true se o middleware parceiro responde (usado pela publicidade do reserva)
    public static boolean parceiroAtivo() {
        try (Socket socket = Seguranca.conectar(util.ipDoMiddleware(util.papelParceiro()),
                util.portaParceiro(util.portaReplicacao), TIMEOUT_MS)) {
            Protocolo.escrever(socket, Protocolo.novo("PING"));
            return "PONG".equals(Protocolo.texto(Protocolo.ler(socket), "tipo"));
        } catch (Exception e) {
            return false;
        }
    }

    private void sincronizarPendentes() {
        while (!paradaManual) {
            try {
                for (JsonObject mensagem : Banco.pendentesReplicacao()) {
                    if (!replicar(mensagem)) break; // parceiro continua fora: tenta no próximo ciclo
                    Banco.marcarReplicada(Protocolo.texto(mensagem, "id"));
                    System.out.println("[" + util.papel + "] pendente " + Protocolo.texto(mensagem, "id")
                        + " sincronizada com " + util.papelParceiro());
                }
            } catch (Exception e) {
                ServerErrorLogger.registrar("INTERNO", "INTERNO", "INTERNO",
                    "replicacaoThreads:sincronizarPendentes", e.getMessage());
            }
            try {
                Thread.sleep(5000);
            } catch (InterruptedException e) {
                return;
            }
        }
    }

    public void fecharServidor() throws IOException {
        paradaManual = true;
        try {
            if (receptor != null && !receptor.isClosed()) receptor.close();
        } catch (Exception e) {
            JOptionPane.showMessageDialog(null,
                "Erro em replicacaoThreads::fecharServidor: " + e.getMessage());
        }
    }
}
