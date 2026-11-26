package br.ufci.memoria.memoriacomum;

import java.rmi.Remote;
import java.rmi.RemoteException;

/**
 * Interface remota implementada pelo SERVIDOR.
 * É o "cardápio" de operações que os clientes podem pedir pela rede.
 */
public interface JogoRemoto extends Remote {

    /** Nome com que o objeto do jogo é registrado no RMI Registry. */
    String NOME_NO_REGISTRY = "JogoMemoria";

    /** Porta do RMI Registry (e também do objeto do jogo). */
    int PORTA = 1099;

    /**
     * Entra na partida. Retorna o número do jogador (0 ou 1),
     * ou -1 se a partida já tiver 2 jogadores.
     */
    int entrarPartida(String nome, ClienteCallback callback) throws RemoteException;

    /** Pede para virar a carta (linha, coluna). O servidor decide se é válido. */
    void virarCarta(int numJogador, int linha, int coluna) throws RemoteException;
}
