package br.ufci.memoria.memoriaservidor;

import br.ufci.memoria.memoriacomum.ClienteCallback;
import br.ufci.memoria.memoriacomum.JogoRemoto;
import java.rmi.RemoteException;
import java.rmi.server.UnicastRemoteObject;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;

/**
 * Objeto remoto do jogo. É aqui que fica o ESTADO OFICIAL da partida:
 * a matriz de cartas, as cartas já encontradas, de quem é a vez e o placar.
 * Os clientes só pedem jogadas; quem decide se valem é o servidor.
 *
 * Os métodos públicos são "synchronized" porque o RMI atende cada chamada
 * remota em uma thread diferente: sem isso, dois clientes poderiam mexer no
 * estado ao mesmo tempo e bagunçá-lo.
 */
public class JogoRemotoImpl extends UnicastRemoteObject implements JogoRemoto {

    private static final int LINHAS = 4;
    private static final int COLUNAS = 4;
    private static final int TOTAL_PARES = LINHAS * COLUNAS / 2;
    /** Tempo (ms) que as duas cartas erradas ficam visíveis antes de esconder. */
    private static final long TEMPO_MOSTRAR_ERRO_MS = 1500;

    private final int[][] cartas = new int[LINHAS][COLUNAS];
    private final boolean[][] encontradas = new boolean[LINHAS][COLUNAS];

    private final ClienteCallback[] jogadores = new ClienteCallback[2];
    private final String[] nomes = new String[2];
    private int numJogadores = 0;

    private int vez = 0;
    private int primeiraLinha = -1;
    private int primeiraColuna = -1;
    private final int[] acertos = new int[2];
    private final int[] erros = new int[2];
    private int paresEncontrados = 0;

    private boolean partidaEmAndamento = false;
    /** true enquanto duas cartas erradas estão à mostra (ninguém pode jogar). */
    private boolean aguardandoEsconder = false;

    /** Usado para esconder as cartas erradas depois de um tempo, sem travar o servidor. */
    private final ScheduledExecutorService agendador = Executors.newSingleThreadScheduledExecutor(r -> {
        Thread t = new Thread(r, "agendador-jogo");
        t.setDaemon(true);
        return t;
    });

    public JogoRemotoImpl() throws RemoteException {
        // Exporta o objeto na mesma porta do Registry (1099): só 1 porta para liberar no firewall.
        super(PORTA);
        sortearCartas();
    }

    // ------------------------------------------------------------------
    // Métodos remotos (chamados pelos clientes)
    // ------------------------------------------------------------------

    @Override
    public synchronized int entrarPartida(String nome, ClienteCallback callback) throws RemoteException {
        if (numJogadores >= 2) {
            System.out.println("Recusado: " + nome + " (partida cheia)");
            return -1;
        }
        int numero = numJogadores;
        jogadores[numero] = callback;
        nomes[numero] = nome;
        numJogadores++;
        System.out.println("Entrou o jogador " + (numero + 1) + ": " + nome);

        if (numJogadores == 1) {
            avisar(0, c -> c.mensagem("Conectado! Aguardando o segundo jogador..."));
        } else {
            iniciarPartida();
        }
        return numero;
    }

    @Override
    public synchronized void virarCarta(int numJogador, int linha, int coluna) throws RemoteException {
        if (!partidaEmAndamento || aguardandoEsconder) {
            return;
        }
        if (numJogador != vez) {
            avisar(numJogador, c -> c.mensagem("Calma! Não é a sua vez."));
            return;
        }
        if (linha < 0 || linha >= LINHAS || coluna < 0 || coluna >= COLUNAS
                || encontradas[linha][coluna]
                || (linha == primeiraLinha && coluna == primeiraColuna)) {
            return; // jogada inválida: ignora
        }

        int valor = cartas[linha][coluna];
        System.out.printf("Jogador %d (%s) virou [%d,%d] = %d%n", vez + 1, nomes[vez], linha, coluna, valor);
        avisarTodos(c -> c.cartaRevelada(linha, coluna, valor));

        if (primeiraLinha == -1) {
            // Primeira carta da jogada: só guarda a posição.
            primeiraLinha = linha;
            primeiraColuna = coluna;
            return;
        }

        // Segunda carta: compara com a primeira.
        int l1 = primeiraLinha;
        int c1 = primeiraColuna;
        primeiraLinha = -1;
        primeiraColuna = -1;

        if (cartas[l1][c1] == valor) {
            encontradas[l1][c1] = true;
            encontradas[linha][coluna] = true;
            acertos[vez]++;
            paresEncontrados++;
            System.out.println("  -> ACERTOU! Continua jogando.");
            enviarPlacar();
            if (paresEncontrados == TOTAL_PARES) {
                finalizarPartida();
            } else {
                int jogadorDaVez = vez;
                avisarTodos(c -> c.vezDoJogador(jogadorDaVez)); // acertou: continua
            }
        } else {
            erros[vez]++;
            System.out.println("  -> ERROU! Passa a vez.");
            enviarPlacar();
            aguardandoEsconder = true;
            agendador.schedule(() -> esconderEPassarVez(l1, c1, linha, coluna),
                    TEMPO_MOSTRAR_ERRO_MS, TimeUnit.MILLISECONDS);
        }
    }

    // ------------------------------------------------------------------
    // Lógica interna
    // ------------------------------------------------------------------

    /** Preenche a matriz com os pares 1..8 embaralhados. */
    private void sortearCartas() {
        List<Integer> valores = new ArrayList<>();
        for (int v = 1; v <= TOTAL_PARES; v++) {
            valores.add(v);
            valores.add(v);
        }
        Collections.shuffle(valores);
        int i = 0;
        for (int l = 0; l < LINHAS; l++) {
            for (int c = 0; c < COLUNAS; c++) {
                cartas[l][c] = valores.get(i++);
                encontradas[l][c] = false;
            }
        }
    }

    private void iniciarPartida() {
        sortearCartas();
        vez = 0;
        primeiraLinha = -1;
        primeiraColuna = -1;
        acertos[0] = acertos[1] = 0;
        erros[0] = erros[1] = 0;
        paresEncontrados = 0;
        aguardandoEsconder = false;
        partidaEmAndamento = true;

        System.out.println("Partida iniciada: " + nomes[0] + " x " + nomes[1]);
        imprimirMatriz();

        for (int i = 0; i < 2; i++) {
            int numero = i;
            avisar(i, c -> c.partidaIniciada(LINHAS, COLUNAS, numero, nomes[0], nomes[1]));
        }
        enviarPlacar();
        avisarTodos(c -> c.vezDoJogador(0));
    }

    /** Chamado pelo agendador depois do tempo de mostrar o erro. */
    private synchronized void esconderEPassarVez(int l1, int c1, int l2, int c2) {
        if (!partidaEmAndamento) {
            return;
        }
        avisarTodos(c -> c.cartasEscondidas(l1, c1, l2, c2));
        vez = 1 - vez;
        aguardandoEsconder = false;
        int novaVez = vez;
        avisarTodos(c -> c.vezDoJogador(novaVez));
    }

    private void finalizarPartida() {
        String resultado;
        if (acertos[0] > acertos[1]) {
            resultado = "Vencedor: " + nomes[0];
        } else if (acertos[1] > acertos[0]) {
            resultado = "Vencedor: " + nomes[1];
        } else {
            resultado = "Empate!";
        }
        resultado += String.format("%n%s: %d acertos, %d erros%n%s: %d acertos, %d erros",
                nomes[0], acertos[0], erros[0], nomes[1], acertos[1], erros[1]);
        System.out.println("Fim de jogo. " + resultado);

        String texto = resultado;
        avisarTodos(c -> c.fimDeJogo(texto));
        reiniciarSala();
    }

    /** Libera a sala para uma nova partida com 2 novos jogadores. */
    private void reiniciarSala() {
        partidaEmAndamento = false;
        aguardandoEsconder = false;
        jogadores[0] = jogadores[1] = null;
        nomes[0] = nomes[1] = null;
        numJogadores = 0;
        System.out.println("Sala livre para uma nova partida.");
    }

    private void enviarPlacar() {
        int a1 = acertos[0], e1 = erros[0], a2 = acertos[1], e2 = erros[1];
        avisarTodos(c -> c.placarAtualizado(a1, e1, a2, e2));
    }

    private void imprimirMatriz() {
        System.out.println("Matriz sorteada (só o servidor conhece):");
        for (int[] linha : cartas) {
            StringBuilder sb = new StringBuilder("   ");
            for (int v : linha) {
                sb.append(v).append(' ');
            }
            System.out.println(sb);
        }
    }

    // ------------------------------------------------------------------
    // Envio de callbacks
    // ------------------------------------------------------------------

    /** Uma chamada de callback que pode falhar pela rede. */
    @FunctionalInterface
    private interface Aviso {
        void enviar(ClienteCallback cliente) throws RemoteException;
    }

    private void avisarTodos(Aviso aviso) {
        for (int i = 0; i < 2; i++) {
            avisar(i, aviso);
        }
    }

    /** Chama o callback de um jogador. Se ele caiu, encerra a partida. */
    private void avisar(int numero, Aviso aviso) {
        ClienteCallback cliente = jogadores[numero];
        if (cliente == null) {
            return;
        }
        try {
            aviso.enviar(cliente);
        } catch (RemoteException e) {
            System.out.println("Jogador " + (numero + 1) + " desconectou: " + e.getMessage());
            jogadorDesconectou(numero);
        }
    }

    private void jogadorDesconectou(int numero) {
        String nome = nomes[numero];
        jogadores[numero] = null;
        int outro = 1 - numero;
        if (jogadores[outro] != null) {
            ClienteCallback cliente = jogadores[outro];
            jogadores[outro] = null; // evita avisar de novo em cascata
            try {
                cliente.fimDeJogo("O adversário (" + nome + ") desconectou. Partida encerrada.");
            } catch (RemoteException ignorada) {
                // o outro também caiu
            }
        }
        reiniciarSala();
    }
}
