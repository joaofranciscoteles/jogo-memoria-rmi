package br.ufci.memoria.memoriacliente;

import br.ufci.memoria.memoriacomum.ClienteCallback;
import java.rmi.RemoteException;
import java.rmi.server.UnicastRemoteObject;
import javax.swing.SwingUtilities;

/**
 * Objeto remoto do CLIENTE: é o "telefone" que o servidor usa para ligar
 * de volta (callback) e avisar o que aconteceu no jogo.
 *
 * Estes métodos rodam numa thread do RMI, não na thread da tela. Por isso
 * cada aviso é repassado para a tela com SwingUtilities.invokeLater.
 */
public class ClienteCallbackImpl extends UnicastRemoteObject implements ClienteCallback {

    private final TelaJogo tela;

    public ClienteCallbackImpl(TelaJogo tela) throws RemoteException {
        super(); // exporta em uma porta livre escolhida automaticamente
        this.tela = tela;
    }

    @Override
    public void partidaIniciada(int linhas, int colunas, int seuNumero, String nome1, String nome2) {
        SwingUtilities.invokeLater(() -> tela.partidaIniciada(linhas, colunas, seuNumero, nome1, nome2));
    }

    @Override
    public void cartaRevelada(int linha, int coluna, int valor) {
        SwingUtilities.invokeLater(() -> tela.cartaRevelada(linha, coluna, valor));
    }

    @Override
    public void cartasEscondidas(int l1, int c1, int l2, int c2) {
        SwingUtilities.invokeLater(() -> tela.cartasEscondidas(l1, c1, l2, c2));
    }

    @Override
    public void vezDoJogador(int numero) {
        SwingUtilities.invokeLater(() -> tela.vezDoJogador(numero));
    }

    @Override
    public void placarAtualizado(int acertos1, int erros1, int acertos2, int erros2) {
        SwingUtilities.invokeLater(() -> tela.placarAtualizado(acertos1, erros1, acertos2, erros2));
    }

    @Override
    public void mensagem(String texto) {
        SwingUtilities.invokeLater(() -> tela.mensagem(texto));
    }

    @Override
    public void fimDeJogo(String resultado) {
        SwingUtilities.invokeLater(() -> tela.fimDeJogo(resultado));
    }
}
