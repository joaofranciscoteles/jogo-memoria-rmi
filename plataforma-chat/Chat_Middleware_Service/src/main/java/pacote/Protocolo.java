package pacote;

import com.google.gson.Gson;
import com.google.gson.JsonObject;
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.io.Writer;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.util.UUID;

// Protocolo JSON do chat: cada pedido e cada resposta é UM objeto JSON em UMA linha
// (texto UTF-8 terminado em '\n'), enviado dentro da conexão TLS.
//
// Exemplo de pedido ENVIAR:
// {"tipo":"ENVIAR","id":"5f0c...","remetente":"Ana","destinatario":"TODOS","plataforma":"DESKTOP",
//  "cor":"navy","avatar":"woman.png","modo":"Fala","conteudo":"Oi!","dataHora":"2026-11-26T14:03:05.123"}
//
// Tipos usados: ENVIAR, LISTAR, HISTORICO, CONFIRMACAO, ERRO, REPLICAR, LOG, PUBLICIDADE.
public class Protocolo {

    public static final Gson gson = new Gson();

    // Desserialização: lê uma linha do socket e converte em objeto JSON
    public static JsonObject ler(Socket socket) throws IOException {
        BufferedReader leitor = new BufferedReader(new InputStreamReader(socket.getInputStream(), StandardCharsets.UTF_8));
        String linha = leitor.readLine();
        if (linha == null) throw new IOException("conexão encerrada sem dados");
        return gson.fromJson(linha, JsonObject.class);
    }

    // Serialização: converte o objeto em texto JSON e envia em uma linha
    public static void escrever(Socket socket, JsonObject objeto) throws IOException {
        Writer escritor = new OutputStreamWriter(socket.getOutputStream(), StandardCharsets.UTF_8);
        escritor.write(gson.toJson(objeto));
        escritor.write("\n");
        escritor.flush();
    }

    public static String texto(JsonObject objeto, String campo) {
        return objeto.has(campo) && !objeto.get(campo).isJsonNull() ? objeto.get(campo).getAsString() : null;
    }

    public static JsonObject novo(String tipo) {
        JsonObject objeto = new JsonObject();
        objeto.addProperty("tipo", tipo);
        objeto.addProperty("middleware", util.papel);
        objeto.addProperty("dataHora", LocalDateTime.now().toString());
        return objeto;
    }

    public static JsonObject erro(String motivo) {
        JsonObject resposta = novo("ERRO");
        resposta.addProperty("motivo", motivo);
        return resposta;
    }

    // Validação dos campos de uma mensagem antes de processar/gravar.
    // Retorna null se estiver tudo certo ou o motivo da recusa.
    public static String validarMensagem(JsonObject m) {
        try {
            UUID.fromString(texto(m, "id"));
        } catch (Exception e) {
            return "id inválido (esperado UUID)";
        }
        String remetente = texto(m, "remetente");
        if (remetente == null || remetente.isBlank() || remetente.length() > 40) return "remetente inválido";
        String modo = texto(m, "modo");
        if (modo == null || !java.util.List.of("Fala", "Grita", "Xinga", "Gif").contains(modo)) return "modo inválido";
        String conteudo = texto(m, "conteudo");
        if (conteudo == null || conteudo.isBlank() || conteudo.length() > 1000) return "conteúdo inválido";
        String plataforma = texto(m, "plataforma");
        if (plataforma == null || !java.util.List.of("DESKTOP", "WEB", "FLUTTER").contains(plataforma)) return "plataforma inválida";
        return null;
    }
}
