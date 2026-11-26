package pacote;

import com.google.gson.JsonObject;
import java.io.IOException;
import java.net.ServerSocket;
import java.net.Socket;
import java.time.LocalDateTime;
import javax.swing.JOptionPane;

// Recebe mensagens (pedido ENVIAR) de um tipo de cliente: DESKTOP (6662), WEB (6672)
// ou TERCEIROS/Flutter (6682). Mesmo padrão do SD-v4: accept loop + uma Virtual Thread
// por conexão; agora com TLS, JSON e gravação no banco em vez do arquivo-texto.
public class recepcaoThreads implements Runnable {

    private final String servico;
    private final int porta;
    private volatile boolean paradaManual = false;
    private ServerSocket receptor;

    public recepcaoThreads(String servico, int portaBase) {
        this.servico = servico;
        this.porta = util.porta(portaBase);
    }

    @Override
    public void run() {
        try {
            receptor = Seguranca.criarServidor(porta);

            while (!paradaManual) {
                Socket cliente = receptor.accept();
                String ipCliente = cliente.getInetAddress().getHostAddress();
                Thread.ofVirtual().start(() -> atenderCliente(cliente, ipCliente));
            }
        } catch (Exception e) {
            if (!paradaManual) {
                JOptionPane.showMessageDialog(null, "Erro recepção " + servico + ": " + e.getMessage());
                ServerErrorLogger.registrar(servico, "INTERNO", "INTERNO",
                    "recepcaoThreads:run", e.getMessage());
            }
        }
    }

    private void atenderCliente(Socket clienteAtual, String ipCliente) {
        try (clienteAtual) {
            clienteAtual.setSoTimeout(10000);
            JsonObject pedido = Protocolo.ler(clienteAtual);
            JsonObject resposta;
            if ("ENVIAR".equals(Protocolo.texto(pedido, "tipo"))) {
                resposta = processarEnvio(pedido);
            } else {
                resposta = Protocolo.erro("tipo de operação não suportado nesta porta");
            }
            Protocolo.escrever(clienteAtual, resposta);
        } catch (Exception e) {
            if (!paradaManual) {
                ServerErrorLogger.registrar(servico, "cliente", ipCliente,
                    "recepcaoThreads:atenderCliente", e.getMessage());
            }
        }
    }

    // 1) valida  2) grava no banco local  3) replica no middleware parceiro  4) confirma ao cliente.
    // A confirmação só sai depois da tentativa de replicação, para que uma mensagem
    // confirmada ao usuário já esteja nos dois bancos sempre que o parceiro estiver no ar.
    public static JsonObject processarEnvio(JsonObject pedido) throws Exception {
        String problema = Protocolo.validarMensagem(pedido);
        if (problema != null) {
            return Protocolo.erro(problema);
        }
        JsonObject mensagem = pedido.deepCopy();
        mensagem.addProperty("tipo", "MENSAGEM");
        mensagem.addProperty("dataHora", LocalDateTime.now().toString()); // relógio do middleware ordena a conversa
        mensagem.addProperty("middleware", util.papel);
        if (Protocolo.texto(mensagem, "destinatario") == null) {
            mensagem.addProperty("destinatario", "TODOS");
        }

        Banco.salvarMensagem(mensagem, false);
        boolean replicou = replicacaoThreads.replicar(mensagem);
        if (replicou) {
            Banco.marcarReplicada(Protocolo.texto(mensagem, "id"));
        }

        JsonObject resposta = Protocolo.novo("CONFIRMACAO");
        resposta.addProperty("id", Protocolo.texto(mensagem, "id"));
        resposta.addProperty("replicada", replicou);
        System.out.println("[" + util.papel + "] mensagem " + Protocolo.texto(mensagem, "id")
            + " de " + Protocolo.texto(mensagem, "remetente") + " gravada"
            + (replicou ? " e replicada em " + util.papelParceiro() : " (replicação pendente)"));
        return resposta;
    }

    public void fecharServidor() throws IOException {
        paradaManual = true;
        try {
            if (receptor != null && !receptor.isClosed()) receptor.close();
        } catch (Exception e) {
            JOptionPane.showMessageDialog(null,
                "Erro em recepcaoThreads::fecharServidor: " + e.getMessage());
        }
    }
}
