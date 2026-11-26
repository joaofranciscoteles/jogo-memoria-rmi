package org.example;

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

// Comunicação do cliente desktop com o middleware.
//
// - TLS: confia apenas no certificado público do middleware (seguranca/confianca.p12).
// - JSON: um pedido e uma resposta por conexão, cada um em uma linha.
// - Failover: conhece os dois middlewares (A e B). Tenta o atual; se a conexão falhar
//   (no início ou durante a execução) troca automaticamente para o outro.
public class Conexao {

    public static final int PORTA_RECEPCAO = 6662; // ENVIAR
    public static final int PORTA_ENVIO    = 6661; // LISTAR
    public static final int PORTA_LOGS     = 6660;

    public static final Gson gson = new Gson();
    public static final Properties config = new Properties();

    private static final String[] papeis = {"A", "B"};
    private static volatile int atual = 0; // começa sempre pelo principal (A)
    private static SSLContext contexto;

    static {
        File arquivo = new File("chat.properties");
        if (arquivo.exists()) {
            try (InputStreamReader leitor = new InputStreamReader(new FileInputStream(arquivo), StandardCharsets.UTF_8)) {
                config.load(leitor);
            } catch (Exception ignored) {
                // sem configuração: usa os valores padrão
            }
        }
    }

    public static String cfg(String chave, String padrao) {
        String valor = config.getProperty(chave);
        return (valor == null || valor.isBlank()) ? padrao : valor.trim();
    }

    public static String servidorWeb() {
        return cfg("servidor.web", "http://127.0.0.1:8080/chat_cliente_web");
    }

    // Letra do middleware que está atendendo este cliente agora
    public static String middlewareAtual() {
        return papeis[atual];
    }

    private static String ip(int indice) {
        return cfg("middleware." + papeis[indice].toLowerCase() + ".ip", "127.0.0.1");
    }

    private static int porta(int indice, int portaBase) {
        int deslocamento = papeis[indice].equals("B") ? Integer.parseInt(cfg("middleware.b.deslocamento", "0")) : 0;
        return portaBase + deslocamento;
    }

    private static synchronized SSLContext contexto() throws Exception {
        if (contexto == null) {
            char[] senha = cfg("tls.senha", "sdchat2026").toCharArray();
            KeyStore confianca = KeyStore.getInstance("PKCS12");
            try (FileInputStream in = new FileInputStream(cfg("tls.truststore", "seguranca/confianca.p12"))) {
                confianca.load(in, senha);
            }
            TrustManagerFactory tmf = TrustManagerFactory.getInstance(TrustManagerFactory.getDefaultAlgorithm());
            tmf.init(confianca);
            contexto = SSLContext.getInstance("TLS");
            contexto.init(null, tmf.getTrustManagers(), null);
        }
        return contexto;
    }

    // Envia o pedido ao middleware atual; se falhar, tenta o outro. Retorna a resposta JSON.
    public static JsonObject requisitar(JsonObject pedido, int portaBase) throws Exception {
        Exception ultimoErro = null;
        for (int tentativa = 0; tentativa < papeis.length; tentativa++) {
            int indice = atual;
            try {
                return requisitarEm(indice, pedido, portaBase);
            } catch (Exception e) {
                ultimoErro = e;
                if (atual == indice) {
                    atual = (indice + 1) % papeis.length; // failover automático
                    System.out.println("Middleware " + papeis[indice] + " indisponível ("
                        + e.getMessage() + "); trocando para o middleware " + papeis[atual]);
                }
            }
        }
        throw ultimoErro;
    }

    private static JsonObject requisitarEm(int indice, JsonObject pedido, int portaBase) throws Exception {
        String ip = ip(indice);
        int porta = porta(indice, portaBase);
        Socket base = new Socket();
        base.connect(new InetSocketAddress(ip, porta), 2000);
        base.setSoTimeout(5000);
        try (SSLSocket socket = (SSLSocket) contexto().getSocketFactory().createSocket(base, ip, porta, true)) {
            socket.startHandshake();
            // Serialização: objeto → texto JSON (uma linha)
            Writer escritor = new OutputStreamWriter(socket.getOutputStream(), StandardCharsets.UTF_8);
            escritor.write(gson.toJson(pedido));
            escritor.write("\n");
            escritor.flush();
            // Desserialização: linha recebida → objeto JSON
            BufferedReader leitor = new BufferedReader(new InputStreamReader(socket.getInputStream(), StandardCharsets.UTF_8));
            String linha = leitor.readLine();
            if (linha == null) throw new java.io.IOException("middleware fechou a conexão");
            return gson.fromJson(linha, JsonObject.class);
        }
    }

    public static String texto(JsonObject objeto, String campo) {
        return objeto.has(campo) && !objeto.get(campo).isJsonNull() ? objeto.get(campo).getAsString() : "";
    }
}
