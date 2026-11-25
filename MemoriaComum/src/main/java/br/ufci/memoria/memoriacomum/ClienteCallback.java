package br.ufci.memoria.memoriacomum;

import java.rmi.Remote;
import java.rmi.RemoteException;

/**
 * Interface remota implementada pelo CLIENTE.
 * O servidor guarda uma referência (stub) para cada cliente e chama estes
 * métodos para avisar, em tempo real, tudo o que acontece na partida (callback).
 */
public interface ClienteCallback extends Remote {

    /** A partida começou. seuNumero = 0 ou 1 (posição deste cliente). */
    void partidaIniciada(int linhas, int colunas, int seuNumero,
                         String nomeJogador1, String nomeJogador2) throws RemoteException;

    /** Uma carta foi virada (por qualquer jogador): mostrar a imagem do valor. */
    void cartaRevelada(int linha, int coluna, int valor) throws RemoteException;

    /** O jogador errou: estas duas cartas voltam a ficar escondidas. */
    void cartasEscondidas(int l1, int c1, int l2, int c2) throws RemoteException;

    /** Agora é a vez do jogador 'numero' (0 ou 1). */
    void vezDoJogador(int numero) throws RemoteException;

    /** Placar oficial, calculado no servidor. */
    void placarAtualizado(int acertos1, int erros1, int acertos2, int erros2) throws RemoteException;

    /** Mensagem informativa (ex.: "Aguardando o segundo jogador..."). */
    void mensagem(String texto) throws RemoteException;

    /** A partida acabou: resultado apurado pelo servidor. */
    void fimDeJogo(String resultado) throws RemoteException;
}
