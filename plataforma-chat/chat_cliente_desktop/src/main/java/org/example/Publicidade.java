package org.example;

import com.google.gson.JsonObject;
import java.net.DatagramPacket;
import java.net.Inet4Address;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.MulticastSocket;
import java.net.NetworkInterface;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.util.Collections;
import java.util.function.Consumer;

// Recebe os avisos de publicidade enviados pelo middleware em multicast (239.0.0.10:6668)
// e entrega a URL da imagem para a tela, que a baixa do servidor Web por HTTP.
public class Publicidade implements Runnable {

    private final Consumer<String> aoReceberUrl;

    public Publicidade(Consumer<String> aoReceberUrl) {
        this.aoReceberUrl = aoReceberUrl;
    }

    @Override
    public void run() {
        try {
            InetAddress grupo = InetAddress.getByName(Conexao.cfg("multicast.grupo", "239.0.0.10"));
            int porta = Integer.parseInt(Conexao.cfg("multicast.porta", "6668"));
            try (MulticastSocket socket = new MulticastSocket(porta)) {
                socket.joinGroup(new InetSocketAddress(grupo, 0), interfaceMulticast());
                byte[] buffer = new byte[2048];
                while (true) {
                    DatagramPacket pacote = new DatagramPacket(buffer, buffer.length);
                    socket.receive(pacote);
                    String json = new String(pacote.getData(), 0, pacote.getLength(), StandardCharsets.UTF_8);
                    JsonObject aviso = Conexao.gson.fromJson(json, JsonObject.class);
                    if ("PUBLICIDADE".equals(Conexao.texto(aviso, "tipo"))) {
                        String url = Conexao.texto(aviso, "url");
                        String esquema = URI.create(url).getScheme();
                        if ("http".equals(esquema) || "https".equals(esquema)) {
                            aoReceberUrl.accept(url);
                        }
                    }
                }
            }
        } catch (Exception e) {
            System.err.println("Publicidade indisponível: " + e.getMessage());
        }
    }

    // Placa de rede para o multicast: multicast.interface (se configurada) ou a primeira
    // placa física ativa com IPv4 (ignora loopback, Docker e placas virtuais).
    private static NetworkInterface interfaceMulticast() throws Exception {
        String nome = Conexao.cfg("multicast.interface", "");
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
        return NetworkInterface.getByInetAddress(InetAddress.getLoopbackAddress());
    }
}
