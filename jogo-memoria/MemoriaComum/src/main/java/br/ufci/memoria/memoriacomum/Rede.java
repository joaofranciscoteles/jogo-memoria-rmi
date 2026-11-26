package br.ufci.memoria.memoriacomum;

import java.net.Inet4Address;
import java.net.InetAddress;
import java.net.NetworkInterface;
import java.util.Collections;

/** Utilitário para descobrir o IP desta máquina na rede. */
public final class Rede {

    private Rede() {
    }

    /**
     * Procura o primeiro IPv4 "de verdade" (placa ativa, que não seja
     * loopback nem placa virtual). Se não achar, devolve 127.0.0.1.
     */
    public static String descobrirIpLocal() {
        try {
            for (NetworkInterface placa : Collections.list(NetworkInterface.getNetworkInterfaces())) {
                String nome = (placa.getDisplayName() + " " + placa.getName()).toLowerCase();
                if (!placa.isUp() || placa.isLoopback() || placa.isVirtual()
                        || nome.contains("virtual") || nome.contains("vmware")
                        || nome.contains("vethernet") || nome.contains("docker")) {
                    continue;
                }
                for (InetAddress endereco : Collections.list(placa.getInetAddresses())) {
                    if (endereco instanceof Inet4Address && !endereco.isLoopbackAddress()
                            && !endereco.isLinkLocalAddress()) {
                        return endereco.getHostAddress();
                    }
                }
            }
        } catch (Exception e) {
            System.err.println("Não foi possível descobrir o IP: " + e.getMessage());
        }
        return "127.0.0.1";
    }
}
