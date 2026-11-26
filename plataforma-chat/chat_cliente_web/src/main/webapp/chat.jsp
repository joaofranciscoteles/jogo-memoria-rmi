<%--
    Document   : chat
    Created on : Oct 15, 2026, 9:24:03 AM
    Author     : joao paulo
--%>

<%@page contentType="text/html" pageEncoding="UTF-8"%>
<!DOCTYPE html>
<html>
    <head>
        <meta http-equiv="Content-Type" content="text/html; charset=UTF-8">
        <title>Sala de conversa</title>
    </head>
    <body>

        <%
            request.setCharacterEncoding("UTF-8");
            String nickname = request.getParameter("txtnickname");
            if (nickname != null) {
                
                nickname = nickname.toLowerCase(new java.util.Locale("pt", "BR"));
                StringBuilder formatado = new StringBuilder();
                boolean inicioPalavra = true;
                for (int i = 0; i < nickname.length();) {
                    int letra = nickname.codePointAt(i);
                    if (Character.isWhitespace(letra) || Character.isSpaceChar(letra)) {
                        inicioPalavra = true;
                    } else if (inicioPalavra) {
                        letra = Character.toTitleCase(letra);
                        inicioPalavra = false;
                    }
                    formatado.appendCodePoint(letra);
                    i += Character.charCount(nickname.codePointAt(i));
                }
                nickname = formatado.toString();
            }
            if (nickname != null) {
                nickname = nickname.trim();
                session.setAttribute("nickname", nickname);
                session.setAttribute("color", request.getParameter("radcolor"));
                session.setAttribute("avatar", request.getParameter("radAvatar"));
            }
            // Sem nickname válido (1 a 40 caracteres) volta para o login
            String nicknameSessao = (String) session.getAttribute("nickname");
            if (nicknameSessao == null || nicknameSessao.isBlank() || nicknameSessao.length() > 40) {
                response.sendRedirect("index.jsp");
                return;
            }
         %>
        <iframe src="topo.jsp" width="100%" height="180"></iframe>
        <iframe name="quadroMensagens" src="mensagem.jsp#fim" width="100%" height="500"></iframe>
        <iframe src="conversa.jsp" width="100%" height="175"></iframe>
    </body>
</html>
