package pacote;

import com.google.gson.JsonObject;
import java.net.DatagramPacket;
import java.net.Inet4Address;
import java.net.InetAddress;
import java.net.MulticastSocket;
import java.net.NetworkInterface;
import java.nio.charset.StandardCharsets;
import java.util.Collections;
import java.util.List;
import javax.swing.JOptionPane;

// Serviço Publicitário: em intervalos regulares (publicidade.intervalo, padrão 10 s) avisa
// por MULTICAST qual propaganda todos os clientes devem exibir.
// O aviso leva só o nome do arquivo e a URL; cada cliente baixa a imagem do servidor Web
// (pasta publicidade/ do Tomcat) por HTTP. Grupo 239.0.0.10:6668, o mesmo das Aulas 2/Urna.
//
// Para não haver dois anúncios ao mesmo tempo, o reserva (B) só anuncia quando o principal
// (A) não responde — assim a publicidade continua funcionando depois do failover.
public class publicidadeThreads implements Runnable {

    private volatile boolean paradaManual = false;
    private MulticastSocket socket;
    private int indice = 0;

    @Override
    public void run() {
        try {
            InetAddress grupo = InetAddress.getByName(util.cfg("multicast.grupo", "239.0.0.10"));
            int portaGrupo = Integer.parseInt(util.cfg("multicast.porta", "6668"));
            int intervalo = Integer.parseInt(util.cfg("publicidade.intervalo", "10"));
            String servidorWeb = util.cfg("servidor.web", "http://127.0.0.1:8080/chat_cliente_web");

            socket = new MulticastSocket();
            socket.setTimeToLive(4);
            NetworkInterface placa = interfaceMulticast();
            if (placa != null) socket.setNetworkInterface(placa);

            while (!paradaManual) {
                try {
                    if (util.papel.equals("A") || !replicacaoThreads.parceiroAtivo()) {
                        List<String> propagandas = Banco.listarPropagandas();
                        if (!propagandas.isEmpty()) {
                            String arquivo = propagandas.get(indice++ % propagandas.size());
                            JsonObject aviso = Protocolo.novo("PUBLICIDADE");
                            aviso.addProperty("arquivo", arquivo);
                            aviso.addProperty("url", servidorWeb + "/publicidade/" + arquivo);
                            byte[] dados = Protocolo.gson.toJson(aviso).getBytes(StandardCharsets.UTF_8);
                            socket.send(new DatagramPacket(dados, dados.length, grupo, portaGrupo));
                            System.out.println("[" + util.papel + "] publicidade enviada: " + arquivo);
                        }
                    }
                } catch (java.sql.SQLException e) {
                    // banco momentaneamente fora: registra e tenta de novo no próximo ciclo
                    ServerErrorLogger.registrar("INTERNO", "INTERNO", "INTERNO",
                        "publicidadeThreads:run", e.getMessage());
                }
                Thread.sleep(intervalo * 1000L);
            }
        } catch (Exception e) {
            if (!paradaManual) {
                JOptionPane.showMessageDialog(null, "Erro no serviço publicitário: " + e.getMessage());
                ServerErrorLogger.registrar("INTERNO", "INTERNO", "INTERNO",
                    "publicidadeThreads:run", e.getMessage());
            }
        }
    }

    // Placa de rede usada no multicast: a de nome multicast.interface (se configurada) ou a
    // primeira placa física ativa com IPv4 (ignora loopback, Docker, VMware, VirtualBox...).
    public static NetworkInterface interfaceMulticast() {
        try {
            String nome = util.cfg("multicast.interface", "");
            if (!nome.isEmpty()) return NetworkInterface.getByName(nome);
            for (NetworkInterface placa : Collections.list(NetworkInterface.getNetworkInterfaces())) {
                String descricao = (placa.getDisplayName() + " " + placa.getName()).toLowerCase();
                if (!placa.isUp() || placa.isLoopback() || placa.isVirtual() || !placa.supportsMulticast()
                        || descricao.contains("virtual") || descricao.contains("vmware")
                        || descricao.contains("docker") || descricao.contains("veth") || descricao.contains("br-")) {
                    continue;
                }
                for (InetAddress endereco : Collections.list(placa.getInetAddresses())) {
                    if (endereco instanceof Inet4Address) return placa;
                }
            }
        } catch (Exception e) {
            ServerErrorLogger.registrar("INTERNO", "INTERNO", "INTERNO",
                "publicidadeThreads:interfaceMulticast", e.getMessage());
        }
        return null;
    }

    public void fecharServidor() {
        paradaManual = true;
        if (socket != null) socket.close();
    }
}
