<%--
    Document   : mensagem
    Created on : Oct 15, 2026, 9:24:24 AM
    Author     : joao paulo
--%>

<%@page contentType="text/html" pageEncoding="UTF-8"
    import="com.google.gson.JsonArray,com.google.gson.JsonObject,com.mycompany.chat_cliente_web.MiddlewareCliente"%>
<%
    response.setHeader("Cache-Control", "no-store");
    StringBuilder historico = new StringBuilder();
    boolean indisponivel = false;
    String figurinhas = request.getContextPath() + "/figurinhas/";

    // Pede o histórico ao serviço Web do middleware (porta 6671): pedido LISTAR em JSON,
    // resposta HISTORICO com a lista de mensagens. TLS + failover automático A -> B.
    try {
        JsonObject pedido = new JsonObject();
        pedido.addProperty("tipo", "LISTAR");
        pedido.addProperty("remetente", (String) session.getAttribute("nickname"));
        JsonObject resposta = MiddlewareCliente.requisitar(pedido, MiddlewareCliente.PORTA_ENVIO);
        JsonArray mensagens = resposta.getAsJsonArray("mensagens");
        for (int i = 0; mensagens != null && i < mensagens.size(); i++) {
            JsonObject m = mensagens.get(i).getAsJsonObject();
            String conteudo = MiddlewareCliente.texto(m, "conteudo");
            historico.append("<div><img src=\"").append(figurinhas)
                .append(MiddlewareCliente.arquivoSeguro(MiddlewareCliente.texto(m, "avatar"), "neutralIcon.png"))
                .append("\" width=\"32\" height=\"32\" alt=\"\"> ")
                .append("<span style=\"color:").append(MiddlewareCliente.escapar(MiddlewareCliente.texto(m, "cor")))
                .append("\"><b>").append(MiddlewareCliente.escapar(MiddlewareCliente.texto(m, "remetente"))).append("</b></span> ")
                .append("<small style=\"color:gray\">[").append(MiddlewareCliente.escapar(MiddlewareCliente.texto(m, "plataforma")))
                .append(" via ").append(MiddlewareCliente.escapar(MiddlewareCliente.texto(m, "middleware"))).append("]</small>");
            switch (MiddlewareCliente.texto(m, "modo")) {
                case "Grita" -> historico.append(" <b><u>GRITA:</u></b> <span style=\"color:red; font-size:larger\">")
                        .append(MiddlewareCliente.escapar(conteudo.toUpperCase())).append("</span>");
                case "Xinga" -> historico.append(" <b><u><i style=\"color:red\">Xinga:</i></u></b> <b style=\"color:red; font-size:xx-large\">")
                        .append(MiddlewareCliente.escapar(conteudo.toUpperCase())).append("!!!!!</b>");
                case "Gif"   -> historico.append(" <b>Envia:</b><br><img src=\"").append(figurinhas).append("gifs/")
                        .append(MiddlewareCliente.arquivoSeguro(conteudo, "coracao.gif")).append("\" alt=\"gif\">");
                default      -> historico.append(" <b>Fala:</b> ").append(MiddlewareCliente.escapar(conteudo));
            }
            historico.append("</div>");
        }
    } catch (Exception e) {
        indisponivel = true;
        MiddlewareCliente.registrarErro("mensagem.jsp:leituraHistorico", e);
    }
%>
<!DOCTYPE html>
<html>
    <head>
        <meta http-equiv="Content-Type" content="text/html; charset=UTF-8">
        <meta http-equiv="refresh" content="3;url=mensagem.jsp?atualizacao=<%= System.currentTimeMillis() %>#fim">
        <title>Mensagens</title>
    </head>
    <body>
        <div><%= historico %></div>
        <% if (indisponivel) { %>
        <p>Em manutenção...</p>
        <% } else { %>
        <p style="color:gray; font-size:small">Conectado ao middleware <%= MiddlewareCliente.middlewareAtual() %> (TLS)</p>
        <% } %>
        <div id="fim"></div>
        <script>
            window.addEventListener('load', () => {
                requestAnimationFrame(() => requestAnimationFrame(() => {
                    const area = document.scrollingElement || document.documentElement;
                    area.scrollTop = area.scrollHeight;
                }));
            });
        </script>
    </body>
</html>
