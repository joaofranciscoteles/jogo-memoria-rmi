<%--
    Document   : conversa
    Created on : Oct 15, 2026, 9:24:42 AM
    Author     : joao paulo
--%>

<%@page contentType="text/html" pageEncoding="UTF-8"
    import="java.util.*,com.google.gson.JsonObject,com.mycompany.chat_cliente_web.MiddlewareCliente"%>
<%!
    // Atalhos de emoji convertidos antes de enviar (o escape de HTML é feito na exibição)
    private String converterEmojis(String texto) {
        return texto.replace("</3", "💔").replace("<3", "❤️")
                .replace("<ok>", "👌").replace(":-)", "😁").replace(";-)", "😉")
                .replace("-_-", "😑").replace("s2_s2", "😍");
    }
%>
<%
    request.setCharacterEncoding("UTF-8");
    String texto = request.getParameter("txtMensagem");
    boolean enviou = request.getParameter("btnEnviar") != null && texto != null && !texto.trim().isEmpty();
    boolean falhaEnvio = false;
    String motivoFalha = "servidor indisponível";

    if (enviou) {
        String nome   = (String) session.getAttribute("nickname");
        String cor    = (String) session.getAttribute("color");
        String avatar = (String) session.getAttribute("avatar");

        if (!Arrays.asList("navy", "red", "black").contains(cor)) cor = "black";
        if (!Arrays.asList("manIcon.png", "woman.png", "neutralIcon.png").contains(avatar)) avatar = "neutralIcon.png";

        String modo = request.getParameter("cbModo");
        if (!Arrays.asList("Fala", "Grita", "Xinga").contains(modo)) modo = "Fala";

        // Mensagem no formato JSON do protocolo (mesmos campos dos clientes desktop e Flutter)
        JsonObject pedido = new JsonObject();
        pedido.addProperty("tipo", "ENVIAR");
        pedido.addProperty("id", UUID.randomUUID().toString());
        pedido.addProperty("remetente", nome);
        pedido.addProperty("destinatario", "TODOS");
        pedido.addProperty("plataforma", "WEB");
        pedido.addProperty("cor", cor);
        pedido.addProperty("avatar", avatar);
        pedido.addProperty("modo", modo);
        pedido.addProperty("conteudo", converterEmojis(texto.trim()));
        pedido.addProperty("dataHora", java.time.LocalDateTime.now().toString());

        // Envia para o serviço Web do middleware (porta 6672) com TLS e failover A -> B
        try {
            JsonObject resposta = MiddlewareCliente.requisitar(pedido, MiddlewareCliente.PORTA_RECEPCAO);
            if ("ERRO".equals(MiddlewareCliente.texto(resposta, "tipo"))) {
                falhaEnvio = true;
                motivoFalha = MiddlewareCliente.texto(resposta, "motivo");
            }
        } catch (Exception e) {
            falhaEnvio = true;
            MiddlewareCliente.registrarErro("conversa.jsp:envioMensagem", e);
        }
    }
%>
<!DOCTYPE html>
<html>
    <head>
        <meta http-equiv="Content-Type" content="text/html; charset=UTF-8">
        <meta name="viewport" content="width=device-width, initial-scale=1">
        <title>Conversa</title>
        <style>
            body { margin: 0; font: 14px Arial, sans-serif; background: #f3f2f1; color: #303438; }
            form { display: flex; align-items: center; justify-content: center; flex-wrap: wrap; gap: 8px; padding: 12px; }
            input, select, button { box-sizing: border-box; height: 34px; border: 1px solid #b9b1ac; border-radius: 5px; background: white; font: inherit; }
            input { width: 255px; max-width: 100%; padding: 0 8px; }
            select, button { padding: 0 10px; }
            .acoes { flex-basis: 100%; text-align: center; }
            .erro { color: red; text-align: center; margin: 0; }
        </style>
    </head>
    <body>
        <form id="frmConversa" name="frmConversa" method="post" action="conversa.jsp">
            <label for="txtMensagem">Mensagem:</label>
            <input id="txtMensagem" type="text" name="txtMensagem" size="200" maxlength="150">
            <label for="cbModo">Modo:</label>
            <select id="cbModo" name="cbModo">
                <option>Fala</option><option>Grita</option><option>Xinga</option>
            </select>
            <label for="cbEmoji">Emoji:</label>
            <select id="cbEmoji" name="cbEmoji" aria-label="Adicionar emoji">
                <option value="">Selecione</option>
                <option>😀</option><option>😁</option><option>😂</option><option>😊</option>
                <option>😍</option><option>😘</option><option>😎</option><option>😮</option>
                <option>😢</option><option>😭</option><option>😡</option><option>👍</option>
                <option>👎</option><option>❤️</option>
            </select>
            <div class="acoes"><input type="submit" name="btnEnviar" value="Enviar"></div>
        </form>
        <% if (falhaEnvio) { %>
        <p class="erro">Não foi possível enviar a mensagem (<%= MiddlewareCliente.escapar(motivoFalha) %>).</p>
        <% } %>
        <script>
            <% if (enviou && !falhaEnvio) { %>
            setTimeout(() => {
                if (parent.frames.quadroMensagens) parent.frames.quadroMensagens.location.reload();
            }, 500);
            <% } %>
            const formulario = document.forms.frmConversa;
            const txtMensagem = formulario.elements.txtMensagem;
            const cbEmoji = formulario.elements.cbEmoji;

            cbEmoji.addEventListener('change', function () {
                if (!this.value) return;
                txtMensagem.setRangeText(this.value, txtMensagem.selectionStart, txtMensagem.selectionEnd, 'end');
                this.value = '';
                txtMensagem.focus();
            });

            formulario.addEventListener('submit', function (event) {
                if (!txtMensagem.value.trim()) {
                    event.preventDefault();
                    txtMensagem.focus();
                    return;
                }
                setTimeout(() => { txtMensagem.value = ''; }, 0);
            });
        </script>
    </body>
</html>
