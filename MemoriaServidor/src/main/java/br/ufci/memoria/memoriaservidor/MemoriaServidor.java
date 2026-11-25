package br.ufci.memoria.memoriaservidor;

import br.ufci.memoria.memoriacomum.JogoRemoto;
import br.ufci.memoria.memoriacomum.Rede;
import java.rmi.registry.LocateRegistry;
import java.rmi.registry.Registry;

/**
 * Programa principal do servidor (middleware).
 * Uso: java -jar MemoriaServidor.jar [IP_DESTA_MAQUINA]
 */
public class MemoriaServidor {

    // Referências estáticas: impedem que o Registry e o jogo sejam
    // recolhidos pelo coletor de lixo enquanto o servidor estiver no ar.
    private static Registry registry;
    private static JogoRemotoImpl jogo;

    public static void main(String[] args) {
        try {
            // 1) IP que vai dentro dos stubs. Precisa ser o IP da rede, não 127.0.0.1,
            //    senão o cliente em outra máquina tenta conectar nele mesmo.
            String ip = args.length > 0 ? args[0] : Rede.descobrirIpLocal();
            System.setProperty("java.rmi.server.hostname", ip);

            // 2) Cria o Registry (a "lista telefônica") dentro deste processo.
            registry = LocateRegistry.createRegistry(JogoRemoto.PORTA);

            // 3) Cria o objeto remoto e publica no Registry com um nome.
            jogo = new JogoRemotoImpl();
            registry.rebind(JogoRemoto.NOME_NO_REGISTRY, jogo);

            System.out.println("==============================================");
            System.out.println(" Servidor do Jogo da Memória no ar!");
            System.out.println(" IP: " + ip + "   Porta: " + JogoRemoto.PORTA);
            System.out.println(" Nome no Registry: " + JogoRemoto.NOME_NO_REGISTRY);
            System.out.println(" Informe este IP nos clientes. Ctrl+C para encerrar.");
            System.out.println("==============================================");
        } catch (Exception e) {
            System.err.println("Erro ao iniciar o servidor: " + e);
            e.printStackTrace();
            System.exit(1);
        }
    }
}
