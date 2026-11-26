package pacote;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

// Acesso ao banco de dados remoto (MySQL) deste middleware.
// Middleware A usa banco.a.url (Banco A); middleware B usa banco.b.url (Banco B).
// Tabelas criadas pelo script banco/criar_banco.sql.
public class Banco {

    private static Connection conectar() throws SQLException {
        String chave = "banco." + util.papel.toLowerCase() + ".url";
        String url = util.cfg(chave, "jdbc:mysql://127.0.0.1:3306/chat")
            + (util.cfg(chave, "").contains("?") ? "&" : "?")
            + "connectTimeout=5000&socketTimeout=10000&useUnicode=true&characterEncoding=UTF-8";
        return DriverManager.getConnection(url, util.cfg("banco.usuario", "chat"), util.cfg("banco.senha", "chat123"));
    }

    // Grava a mensagem. INSERT IGNORE + chave primária UUID: se a mesma mensagem chegar
    // duas vezes (reenvio do cliente ou replicação repetida), a segunda é ignorada.
    // Retorna true se a mensagem era nova.
    public static boolean salvarMensagem(JsonObject m, boolean replicada) throws SQLException {
        String sql = "INSERT IGNORE INTO mensagens(id, remetente, destinatario, plataforma, cor, avatar, modo, "
                   + "conteudo, data_hora, middleware_origem, replicada) VALUES (?,?,?,?,?,?,?,?,?,?,?)";
        try (Connection conexao = conectar();
             PreparedStatement pstm = conexao.prepareStatement(sql)) {
            pstm.setString(1, Protocolo.texto(m, "id"));
            pstm.setString(2, Protocolo.texto(m, "remetente"));
            pstm.setString(3, valorOu(Protocolo.texto(m, "destinatario"), "TODOS"));
            pstm.setString(4, Protocolo.texto(m, "plataforma"));
            pstm.setString(5, valorOu(Protocolo.texto(m, "cor"), "black"));
            pstm.setString(6, valorOu(Protocolo.texto(m, "avatar"), "neutralIcon.png"));
            pstm.setString(7, Protocolo.texto(m, "modo"));
            pstm.setString(8, Protocolo.texto(m, "conteudo"));
            pstm.setTimestamp(9, Timestamp.valueOf(LocalDateTime.parse(Protocolo.texto(m, "dataHora"))));
            pstm.setString(10, valorOu(Protocolo.texto(m, "middleware"), util.papel));
            pstm.setBoolean(11, replicada);
            boolean nova = pstm.executeUpdate() > 0;
            registrarUsuario(conexao, m);
            return nova;
        }
    }

    // Guarda/atualiza os dados do usuário (cor, avatar, plataforma e último acesso)
    private static void registrarUsuario(Connection conexao, JsonObject m) throws SQLException {
        String sql = "INSERT INTO usuarios(nickname, cor, avatar, plataforma, ultimo_acesso) VALUES (?,?,?,?,NOW(3)) "
                   + "ON DUPLICATE KEY UPDATE cor=VALUES(cor), avatar=VALUES(avatar), "
                   + "plataforma=VALUES(plataforma), ultimo_acesso=NOW(3)";
        try (PreparedStatement pstm = conexao.prepareStatement(sql)) {
            pstm.setString(1, Protocolo.texto(m, "remetente"));
            pstm.setString(2, valorOu(Protocolo.texto(m, "cor"), "black"));
            pstm.setString(3, valorOu(Protocolo.texto(m, "avatar"), "neutralIcon.png"));
            pstm.setString(4, Protocolo.texto(m, "plataforma"));
            pstm.executeUpdate();
        }
    }

    // Últimas mensagens visíveis para 'usuario' (públicas, enviadas por ele ou para ele),
    // em ordem cronológica.
    public static JsonArray listarMensagens(String usuario, int limite) throws SQLException {
        String sql = "SELECT * FROM (SELECT * FROM mensagens "
                   + "WHERE destinatario = 'TODOS' OR destinatario = ? OR remetente = ? "
                   + "ORDER BY data_hora DESC, id DESC LIMIT ?) ultimas ORDER BY data_hora, id";
        JsonArray lista = new JsonArray();
        try (Connection conexao = conectar();
             PreparedStatement pstm = conexao.prepareStatement(sql)) {
            pstm.setString(1, valorOu(usuario, ""));
            pstm.setString(2, valorOu(usuario, ""));
            pstm.setInt(3, limite);
            try (ResultSet rs = pstm.executeQuery()) {
                while (rs.next()) {
                    lista.add(linhaParaJson(rs));
                }
            }
        }
        return lista;
    }

    // Mensagens que ainda não chegaram ao middleware parceiro
    public static List<JsonObject> pendentesReplicacao() throws SQLException {
        List<JsonObject> lista = new ArrayList<>();
        try (Connection conexao = conectar();
             PreparedStatement pstm = conexao.prepareStatement(
                 "SELECT * FROM mensagens WHERE replicada = FALSE ORDER BY data_hora LIMIT 100");
             ResultSet rs = pstm.executeQuery()) {
            while (rs.next()) {
                lista.add(linhaParaJson(rs));
            }
        }
        return lista;
    }

    public static void marcarReplicada(String id) throws SQLException {
        try (Connection conexao = conectar();
             PreparedStatement pstm = conexao.prepareStatement("UPDATE mensagens SET replicada = TRUE WHERE id = ?")) {
            pstm.setString(1, id);
            pstm.executeUpdate();
        }
    }

    // Arquivos de propaganda ativos (a imagem fica na pasta publicidade/ do servidor Web)
    public static List<String> listarPropagandas() throws SQLException {
        List<String> lista = new ArrayList<>();
        try (Connection conexao = conectar();
             PreparedStatement pstm = conexao.prepareStatement("SELECT arquivo FROM propagandas WHERE ativa = TRUE ORDER BY id");
             ResultSet rs = pstm.executeQuery()) {
            while (rs.next()) {
                lista.add(rs.getString("arquivo"));
            }
        }
        return lista;
    }

    private static JsonObject linhaParaJson(ResultSet rs) throws SQLException {
        JsonObject m = new JsonObject();
        m.addProperty("tipo", "MENSAGEM");
        m.addProperty("id", rs.getString("id"));
        m.addProperty("remetente", rs.getString("remetente"));
        m.addProperty("destinatario", rs.getString("destinatario"));
        m.addProperty("plataforma", rs.getString("plataforma"));
        m.addProperty("cor", rs.getString("cor"));
        m.addProperty("avatar", rs.getString("avatar"));
        m.addProperty("modo", rs.getString("modo"));
        m.addProperty("conteudo", rs.getString("conteudo"));
        m.addProperty("dataHora", rs.getTimestamp("data_hora").toLocalDateTime().toString());
        m.addProperty("middleware", rs.getString("middleware_origem"));
        return m;
    }

    private static String valorOu(String valor, String padrao) {
        return (valor == null || valor.isBlank()) ? padrao : valor;
    }
}
