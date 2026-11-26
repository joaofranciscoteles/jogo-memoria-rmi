<%--
    Document   : topo
    Created on : Oct 15, 2026, 9:24:03 AM
    Author     : joao paulo
--%>

<%@page contentType="text/html" pageEncoding="UTF-8" import="com.mycompany.chat_cliente_web.MiddlewareCliente"%>
<!DOCTYPE html>
<html>
    <head>
        <meta http-equiv="Content-Type" content="text/html; charset=UTF-8">
        <title>Topo</title>
        <style>
            body { margin: 0; display: flex; align-items: center; justify-content: space-between; font-family: Arial, sans-serif; }
            #usuario { padding: 10px; }
            #publicidade { height: 160px; display: flex; align-items: center; gap: 8px; padding-right: 10px; color: gray; font-size: small; }
            #propaganda { max-height: 160px; max-width: 420px; }
        </style>
    </head>
    <body>
        <%-- Avatar servido da pasta /figurinhas/ centralizada no servidor Web --%>
        <div id="usuario">
            <img alt="avatar" src="figurinhas/<%= MiddlewareCliente.arquivoSeguro((String) session.getAttribute("avatar"), "neutralIcon.png") %>" width="64" height="64">
            <span style="font-size: 144%; color: <%= MiddlewareCliente.escapar((String) session.getAttribute("color")) %>;">
                <b><%= MiddlewareCliente.escapar((String) session.getAttribute("nickname")) %></b>
            </span>
        </div>
        <%-- Espaço da publicidade: o aviso chega por WebSocket (gateway do multicast no Tomcat)
             e a imagem é buscada por HTTP na pasta pública publicidade/ --%>
        <div id="publicidade">
            <span id="statusPublicidade">Aguardando publicidade...</span>
            <img id="propaganda" alt="publicidade" hidden>
        </div>
        <script>
            function conectarPublicidade() {
                const esquema = location.protocol === 'https:' ? 'wss://' : 'ws://';
                const ws = new WebSocket(esquema + location.host + '<%= request.getContextPath() %>/publicidade-ws');
                ws.onmessage = (evento) => {
                    const aviso = JSON.parse(evento.data);
                    if (aviso.tipo !== 'PUBLICIDADE' || !/^https?:\/\//.test(aviso.url)) return;
                    const img = document.getElementById('propaganda');
                    img.src = aviso.url;
                    img.hidden = false;
                    document.getElementById('statusPublicidade').textContent = '';
                };
                ws.onclose = () => setTimeout(conectarPublicidade, 3000); // reconecta sozinho
            }
            conectarPublicidade();
        </script>
    </body>
</html>
