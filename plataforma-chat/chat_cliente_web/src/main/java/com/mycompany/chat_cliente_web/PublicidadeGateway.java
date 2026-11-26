package com.mycompany.chat_cliente_web;

import com.google.gson.JsonObject;
import jakarta.servlet.ServletContextEvent;
import jakarta.servlet.ServletContextListener;
import jakarta.servlet.annotation.WebListener;
import jakarta.websocket.Session;
import java.net.DatagramPacket;
import java.net.Inet4Address;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.MulticastSocket;
import java.net.NetworkInterface;
import java.nio.charset.StandardCharsets;
import java.util.Collections;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

// Gateway multicast -> WebSocket.
// Navegadores não recebem UDP multicast; então o Tomcat entra no grupo 239.0.0.10:6668,
// recebe o aviso de publicidade do middleware e o repassa por WebSocket a todos os
// navegadores conectados em /publicidade-ws. Assim o cliente web troca de propaganda
// no mesmo instante que o desktop e o Flutter.
@WebListener
public class PublicidadeGateway implements ServletContextListener {

    static final Set<Session> navegadores = ConcurrentHashMap.newKeySet();
    static volatile String ultimoAviso = null;

    private volatile boolean ativo = true;
    private MulticastSocket socket;

    @Override
    public void contextInitialized(ServletContextEvent evento) {
        Thread receptor = new Thread(this::receberMulticast, "gateway-publicidade");
        receptor.setDaemon(true);
        receptor.start();
    }

    @Override
    public void contextDestroyed(ServletContextEvent evento) {
        ativo = false;
        if (socket != null) socket.close();
    }

    private void receberMulticast() {
        try {
            InetAddress grupo = InetAddress.getByName(MiddlewareCliente.cfg("multicast.grupo", "239.0.0.10"));
            int porta = Integer.parseInt(MiddlewareCliente.cfg("multicast.porta", "6668"));
            socket = new MulticastSocket(porta);
            socket.joinGroup(new InetSocketAddress(grupo, 0), interfaceMulticast());
            byte[] buffer = new byte[2048];
            while (ativo) {
                DatagramPacket pacote = new DatagramPacket(buffer, buffer.length);
                socket.receive(pacote);
                String json = new String(pacote.getData(), 0, pacote.getLength(), StandardCharsets.UTF_8);
                JsonObject aviso = MiddlewareCliente.gson.fromJson(json, JsonObject.class);
                if (!"PUBLICIDADE".equals(MiddlewareCliente.texto(aviso, "tipo"))) continue;
                ultimoAviso = json;
                for (Session navegador : navegadores) {
                    try {
                        synchronized (navegador) {
                            navegador.getBasicRemote().sendText(json);
                        }
                    } catch (Exception e) {
                        navegadores.remove(navegador);
                    }
                }
            }
        } catch (Exception e) {
            if (ativo) MiddlewareCliente.registrarErro("PublicidadeGateway:receberMulticast", e);
        }
    }

    private static NetworkInterface interfaceMulticast() throws Exception {
        String nome = MiddlewareCliente.cfg("multicast.interface", "");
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
