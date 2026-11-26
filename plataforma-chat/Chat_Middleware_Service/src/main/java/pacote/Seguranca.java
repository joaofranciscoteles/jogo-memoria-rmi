package pacote;

import java.io.FileInputStream;
import java.net.InetSocketAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.security.KeyStore;
import javax.net.ssl.KeyManagerFactory;
import javax.net.ssl.SSLContext;
import javax.net.ssl.SSLServerSocket;
import javax.net.ssl.SSLSocket;
import javax.net.ssl.TrustManagerFactory;

// Criptografia da comunicação com TLS (Transport Layer Security).
//
// - O middleware tem um par de chaves (privada + certificado público) no arquivo
//   seguranca/middleware.p12, gerado pelo script seguranca/gerar-certificado.
// - Os clientes recebem apenas o certificado público (confianca.p12 para Java,
//   middleware.pem para Flutter) e só aceitam conversar com quem provar possuir
//   a chave privada correspondente.
// - No handshake TLS as duas pontas combinam chaves de sessão (ECDHE) e, a partir
//   daí, todo o JSON trafega cifrado e autenticado (AES-GCM / ChaCha20-Poly1305).
public class Seguranca {

    private static SSLContext contextoServidor;
    private static SSLContext contextoCliente;

    private static char[] senha() {
        return util.cfg("tls.senha", "sdchat2026").toCharArray();
    }

    // Contexto com a CHAVE PRIVADA do middleware (lado servidor do TLS)
    private static synchronized SSLContext contextoServidor() throws Exception {
        if (contextoServidor == null) {
            KeyStore chaves = KeyStore.getInstance("PKCS12");
            try (FileInputStream in = new FileInputStream(util.cfg("tls.keystore", "seguranca/middleware.p12"))) {
                chaves.load(in, senha());
            }
            KeyManagerFactory kmf = KeyManagerFactory.getInstance(KeyManagerFactory.getDefaultAlgorithm());
            kmf.init(chaves, senha());
            contextoServidor = SSLContext.getInstance("TLS");
            contextoServidor.init(kmf.getKeyManagers(), null, null);
        }
        return contextoServidor;
    }

    // Contexto que confia somente no certificado do middleware (usado na replicação A <-> B)
    private static synchronized SSLContext contextoCliente() throws Exception {
        if (contextoCliente == null) {
            KeyStore confianca = KeyStore.getInstance("PKCS12");
            try (FileInputStream in = new FileInputStream(util.cfg("tls.truststore", "seguranca/confianca.p12"))) {
                confianca.load(in, senha());
            }
            TrustManagerFactory tmf = TrustManagerFactory.getInstance(TrustManagerFactory.getDefaultAlgorithm());
            tmf.init(confianca);
            contextoCliente = SSLContext.getInstance("TLS");
            contextoCliente.init(null, tmf.getTrustManagers(), null);
        }
        return contextoCliente;
    }

    // Cria um ServerSocket TLS na porta informada (substitui o new ServerSocket(porta) antigo)
    public static ServerSocket criarServidor(int porta) throws Exception {
        SSLServerSocket servidor = (SSLServerSocket) contextoServidor().getServerSocketFactory().createServerSocket();
        servidor.setReuseAddress(true);
        servidor.bind(new InetSocketAddress(porta));
        servidor.setEnabledProtocols(new String[]{"TLSv1.3", "TLSv1.2"});
        return servidor;
    }

    // Abre uma conexão TLS com outro middleware
    public static Socket conectar(String ip, int porta, int timeoutMs) throws Exception {
        Socket base = new Socket();
        base.connect(new InetSocketAddress(ip, porta), timeoutMs);
        base.setSoTimeout(timeoutMs);
        SSLSocket socket = (SSLSocket) contextoCliente().getSocketFactory().createSocket(base, ip, porta, true);
        socket.startHandshake();
        return socket;
    }
}
