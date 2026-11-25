package br.ufci.memoria.memoriacliente;

import br.ufci.memoria.memoriacomum.JogoRemoto;
import br.ufci.memoria.memoriacomum.Rede;
import java.awt.GridLayout;
import java.rmi.registry.LocateRegistry;
import java.rmi.registry.Registry;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JTextField;
import javax.swing.SwingUtilities;
import javax.swing.UIManager;

/**
 * Programa principal do cliente.
 * Uso: java -jar MemoriaCliente.jar   (os dados são pedidos numa janela)
 */
public class MemoriaCliente {

    // Mantém o callback vivo (senão o coletor de lixo pode desexportá-lo).
    private static ClienteCallbackImpl callback;

    public static void main(String[] args) {
        try {
            UIManager.setLookAndFeel(UIManager.getSystemLookAndFeelClassName());
        } catch (Exception ignorada) {
            // usa o visual padrão
        }

        JTextField campoNome = new JTextField("Jogador");
        JTextField campoServidor = new JTextField(args.length > 0 ? args[0] : "localhost");
        JTextField campoMeuIp = new JTextField(Rede.descobrirIpLocal());
        JPanel painel = new JPanel(new GridLayout(0, 1, 4, 4));
        painel.add(new JLabel("Seu nome:"));
        painel.add(campoNome);
        painel.add(new JLabel("IP do servidor:"));
        painel.add(campoServidor);
        painel.add(new JLabel("IP desta máquina (para o servidor te chamar de volta):"));
        painel.add(campoMeuIp);

        int opcao = JOptionPane.showConfirmDialog(null, painel, "Jogo da Memória RMI",
                JOptionPane.OK_CANCEL_OPTION, JOptionPane.PLAIN_MESSAGE);
        if (opcao != JOptionPane.OK_OPTION) {
            System.exit(0);
        }
        String nome = campoNome.getText().trim();
        String ipServidor = campoServidor.getText().trim();

        try {
            // 1) IP que vai dentro do stub do NOSSO callback. O servidor usa
            //    esse IP para chamar de volta, então tem que ser o IP da rede.
            System.setProperty("java.rmi.server.hostname", campoMeuIp.getText().trim());

            // 2) Procura o jogo no Registry do servidor (a "lista telefônica").
            Registry registry = LocateRegistry.getRegistry(ipServidor, JogoRemoto.PORTA);
            JogoRemoto jogo = (JogoRemoto) registry.lookup(JogoRemoto.NOME_NO_REGISTRY);

            // 3) Cria a tela e o objeto de callback e entra na partida.
            TelaJogo tela = new TelaJogo(nome);
            tela.setJogo(jogo);
            callback = new ClienteCallbackImpl(tela);
            SwingUtilities.invokeLater(() -> tela.setVisible(true));

            int numero = jogo.entrarPartida(nome, callback);
            if (numero < 0) {
                JOptionPane.showMessageDialog(null, "A partida já tem 2 jogadores. Tente mais tarde.");
                System.exit(0);
            }
        } catch (Exception e) {
            JOptionPane.showMessageDialog(null,
                    "Não foi possível conectar ao servidor " + ipServidor + ":\n" + e,
                    "Erro de conexão", JOptionPane.ERROR_MESSAGE);
            System.exit(1);
        }
    }
}
