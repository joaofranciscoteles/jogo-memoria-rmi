package br.ufci.memoria.memoriacliente;

import br.ufci.memoria.memoriacomum.JogoRemoto;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.GridLayout;
import java.awt.Image;
import java.net.URL;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import javax.swing.BorderFactory;
import javax.swing.ImageIcon;
import javax.swing.JButton;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.SwingConstants;
import javax.swing.WindowConstants;

/** Janela do jogo (interface Swing). Só mostra o que o servidor manda. */
public class TelaJogo extends JFrame {

    private static final int TAMANHO_CARTA = 110;

    private JogoRemoto jogo;
    private int meuNumero = -1;
    private String[] nomes = {"Jogador 1", "Jogador 2"};
    private boolean minhaVez = false;

    private JButton[][] botoes;
    private final JPanel painelCartas = new JPanel();
    private final JLabel lblStatus = new JLabel("Conectando...", SwingConstants.CENTER);
    private final JLabel lblPlacar = new JLabel(" ", SwingConstants.CENTER);

    private final Map<String, ImageIcon> cacheImagens = new HashMap<>();

    /** Chamadas ao servidor rodam fora da thread da tela, para a janela não travar. */
    private final ExecutorService rede = Executors.newSingleThreadExecutor(r -> {
        Thread t = new Thread(r, "chamadas-rmi");
        t.setDaemon(true);
        return t;
    });

    public TelaJogo(String meuNome) {
        super("Jogo da Memória RMI - " + meuNome);
        setDefaultCloseOperation(WindowConstants.EXIT_ON_CLOSE);
        setLayout(new BorderLayout(5, 5));

        lblStatus.setFont(lblStatus.getFont().deriveFont(Font.BOLD, 18f));
        lblStatus.setBorder(BorderFactory.createEmptyBorder(8, 8, 4, 8));
        lblPlacar.setFont(lblPlacar.getFont().deriveFont(15f));
        lblPlacar.setBorder(BorderFactory.createEmptyBorder(4, 8, 8, 8));

        painelCartas.setBorder(BorderFactory.createEmptyBorder(5, 10, 5, 10));
        painelCartas.add(new JLabel("Aguardando a partida começar..."));

        add(lblStatus, BorderLayout.NORTH);
        add(painelCartas, BorderLayout.CENTER);
        add(lblPlacar, BorderLayout.SOUTH);
        setSize(520, 600);
        setLocationRelativeTo(null);
    }

    public void setJogo(JogoRemoto jogo) {
        this.jogo = jogo;
    }

    // ---------------- Avisos vindos do servidor ----------------

    public void partidaIniciada(int linhas, int colunas, int seuNumero, String nome1, String nome2) {
        meuNumero = seuNumero;
        nomes = new String[]{nome1, nome2};
        painelCartas.removeAll();
        painelCartas.setLayout(new GridLayout(linhas, colunas, 6, 6));
        botoes = new JButton[linhas][colunas];
        for (int l = 0; l < linhas; l++) {
            for (int c = 0; c < colunas; c++) {
                JButton b = new JButton();
                b.setPreferredSize(new Dimension(TAMANHO_CARTA, TAMANHO_CARTA));
                b.setFocusPainted(false);
                esconder(b);
                int linha = l, coluna = c;
                b.addActionListener(e -> clicouNaCarta(linha, coluna));
                botoes[l][c] = b;
                painelCartas.add(b);
            }
        }
        pack();
        setLocationRelativeTo(null);
        painelCartas.revalidate();
        painelCartas.repaint();
    }

    public void cartaRevelada(int linha, int coluna, int valor) {
        JButton b = botoes[linha][coluna];
        ImageIcon img = imagem(valor + ".png");
        if (img != null) {
            b.setIcon(img);
            b.setText(null);
        } else {
            b.setIcon(null);
            b.setText(String.valueOf(valor)); // sem imagem: mostra o número
            b.setFont(b.getFont().deriveFont(Font.BOLD, 32f));
        }
        b.setBackground(Color.WHITE);
        b.putClientProperty("revelada", true);
    }

    public void cartasEscondidas(int l1, int c1, int l2, int c2) {
        esconder(botoes[l1][c1]);
        esconder(botoes[l2][c2]);
    }

    public void vezDoJogador(int numero) {
        minhaVez = (numero == meuNumero);
        if (minhaVez) {
            lblStatus.setText("Sua vez! Escolha duas cartas.");
            lblStatus.setForeground(new Color(0, 130, 0));
        } else {
            lblStatus.setText("Vez de " + nomes[numero] + ". Aguarde...");
            lblStatus.setForeground(Color.DARK_GRAY);
        }
    }

    public void placarAtualizado(int acertos1, int erros1, int acertos2, int erros2) {
        lblPlacar.setText(String.format("%s: %d acertos / %d erros     %s: %d acertos / %d erros",
                nomes[0], acertos1, erros1, nomes[1], acertos2, erros2));
    }

    public void mensagem(String texto) {
        lblStatus.setText(texto);
        lblStatus.setForeground(Color.BLUE);
    }

    public void fimDeJogo(String resultado) {
        minhaVez = false;
        lblStatus.setText("Fim de jogo!");
        lblStatus.setForeground(Color.RED);
        JOptionPane.showMessageDialog(this, resultado, "Fim de jogo", JOptionPane.INFORMATION_MESSAGE);
    }

    // ---------------- Ações do usuário ----------------

    private void clicouNaCarta(int linha, int coluna) {
        if (!minhaVez) {
            mensagem("Não é a sua vez.");
            return;
        }
        if (Boolean.TRUE.equals(botoes[linha][coluna].getClientProperty("revelada"))) {
            return;
        }
        // Só PEDE ao servidor. Quem revela a carta é o callback cartaRevelada.
        rede.submit(() -> {
            try {
                jogo.virarCarta(meuNumero, linha, coluna);
            } catch (Exception e) {
                javax.swing.SwingUtilities.invokeLater(() -> JOptionPane.showMessageDialog(this,
                        "Falha ao falar com o servidor:\n" + e.getMessage(), "Erro", JOptionPane.ERROR_MESSAGE));
            }
        });
    }

    // ---------------- Imagens ----------------

    private void esconder(JButton b) {
        ImageIcon verso = imagem("verso.png");
        b.setIcon(verso);
        b.setText(verso == null ? "?" : null);
        b.setBackground(new Color(60, 90, 160));
        b.putClientProperty("revelada", false);
    }

    /** Carrega uma imagem da pasta /imagens que vai DENTRO do JAR do cliente. */
    private ImageIcon imagem(String arquivo) {
        return cacheImagens.computeIfAbsent(arquivo, nome -> {
            URL url = getClass().getResource("/imagens/" + nome);
            if (url == null) {
                return null;
            }
            Image img = new ImageIcon(url).getImage()
                    .getScaledInstance(TAMANHO_CARTA - 10, TAMANHO_CARTA - 10, Image.SCALE_SMOOTH);
            return new ImageIcon(img);
        });
    }
}
