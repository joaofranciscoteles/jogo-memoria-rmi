package com.mycompany.chat_cliente_web;

import com.google.gson.Gson;
import com.google.gson.JsonObject;
import java.io.BufferedReader;
import java.io.File;
import java.io.FileInputStream;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.io.Writer;
import java.net.InetSocketAddress;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.security.KeyStore;
import java.util.Properties;
import javax.net.ssl.SSLContext;
import javax.net.ssl.SSLSocket;
import javax.net.ssl.TrustManagerFactory;

// Lado Java do cliente web (roda dentro do Tomcat) que conversa com o middleware.
// Mesmo contrato dos outros clientes: TLS + uma linha JSON por pedido/resposta
// + failover automático do middleware A para o B.
//
// Configuração: $CATALINA_BASE/conf/chat.properties (o truststore é procurado na mesma pasta
// quando o caminho for relativo).
public class MiddlewareCliente {

    public static final int PORTA_RECEPCAO = 6672; // ENVIAR (serviço Web)
    public static final int PORTA_ENVIO    = 6671; // LISTAR (serviço Web)
    public static final int PORTA_LOGS     = 6660;

    public static final Gson gson = new Gson();
    private static final Properties config = new Properties();
    private static final File pastaConfig = new File(System.getProperty("catalina.base", "."), "conf");

    private static final String[] papeis = {"A", "B"};
    private static volatile int atual = 0;
    private static SSLContext contexto;

    static {
        File arquivo = new File(pastaConfig, "chat.properties");
        if (arquivo.exists()) {
            try (InputStreamReader leitor = new InputStreamReader(new FileInputStream(arquivo), StandardCharsets.UTF_8)) {
                config.load(leitor);
            } catch (Exception ignored) {
                // sem configuração: valores padrão
            }
        }
    }

    public static String cfg(String chave, String padrao) {
        String valor = config.getProperty(chave);
        return (valor == null || valor.isBlank()) ? padrao : valor.trim();
    }

    public static String middlewareAtual() {
        return papeis[atual];
    }

    private static synchronized SSLContext contexto() throws Exception {
        if (contexto == null) {
            char[] senha = cfg("tls.senha", "sdchat2026").toCharArray();
            File arquivo = new File(cfg("tls.truststore", "confianca.p12"));
            if (!arquivo.isAbsolute()) {
                arquivo = new File(pastaConfig, arquivo.getName());
            }
            KeyStore confianca = KeyStore.getInstance("PKCS12");
            try (FileInputStream in = new FileInputStream(arquivo)) {
                confianca.load(in, senha);
            }
            TrustManagerFactory tmf = TrustManagerFactory.getInstance(TrustManagerFactory.getDefaultAlgorithm());
            tmf.init(confianca);
            contexto = SSLContext.getInstance("TLS");
            contexto.init(null, tmf.getTrustManagers(), null);
        }
        return contexto;
    }

    // Tenta o middleware atual; se falhar, troca automaticamente para o outro
    public static JsonObject requisitar(JsonObject pedido, int portaBase) throws Exception {
        Exception ultimoErro = null;
        for (int tentativa = 0; tentativa < papeis.length; tentativa++) {
            int indice = atual;
            try {
                return requisitarEm(indice, pedido, portaBase);
            } catch (Exception e) {
                ultimoErro = e;
                if (atual == indice) {
                    atual = (indice + 1) % papeis.length;
                }
            }
        }
        throw ultimoErro;
    }

    private static JsonObject requisitarEm(int indice, JsonObject pedido, int portaBase) throws Exception {
        String ip = cfg("middleware." + papeis[indice].toLowerCase() + ".ip", "127.0.0.1");
        int porta = portaBase + (papeis[indice].equals("B") ? Integer.parseInt(cfg("middleware.b.deslocamento", "0")) : 0);
        Socket base = new Socket();
        base.connect(new InetSocketAddress(ip, porta), 2000);
        base.setSoTimeout(5000);
        try (SSLSocket socket = (SSLSocket) contexto().getSocketFactory().createSocket(base, ip, porta, true)) {
            socket.startHandshake();
            Writer escritor = new OutputStreamWriter(socket.getOutputStream(), StandardCharsets.UTF_8);
            escritor.write(gson.toJson(pedido));
            escritor.write("\n");
            escritor.flush();
            BufferedReader leitor = new BufferedReader(new InputStreamReader(socket.getInputStream(), StandardCharsets.UTF_8));
            String linha = leitor.readLine();
            if (linha == null) throw new java.io.IOException("middleware fechou a conexão");
            return gson.fromJson(linha, JsonObject.class);
        }
    }

    // Envia o erro ao coletor de logs do middleware (falha silenciosa)
    public static void registrarErro(String classeMetodo, Exception e) {
        try {
            JsonObject log = new JsonObject();
            log.addProperty("tipo", "LOG");
            log.addProperty("plataforma", "WEB");
            log.addProperty("computador", java.net.InetAddress.getLocalHost().getHostName());
            log.addProperty("ip", java.net.InetAddress.getLocalHost().getHostAddress());
            log.addProperty("classeMetodo", classeMetodo);
            log.addProperty("mensagem", e.getMessage() != null ? e.getMessage() : e.getClass().getName());
            requisitar(log, PORTA_LOGS);
        } catch (Exception ignored) {
        }
    }

    public static String texto(JsonObject objeto, String campo) {
        return objeto.has(campo) && !objeto.get(campo).isJsonNull() ? objeto.get(campo).getAsString() : "";
    }

    public static String escapar(String valor) {
        if (valor == null) return "";
        return valor.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;")
                    .replace("\"", "&quot;").replace("'", "&#39;");
    }

    public static String arquivoSeguro(String nome, String padrao) {
        return nome != null && nome.matches("[A-Za-z0-9_.-]{1,60}") ? nome : padrao;
    }
}
