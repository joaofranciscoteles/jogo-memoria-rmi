package com.mycompany.chat_cliente_web;

import jakarta.websocket.OnClose;
import jakarta.websocket.OnError;
import jakarta.websocket.OnOpen;
import jakarta.websocket.Session;
import jakarta.websocket.server.ServerEndpoint;

// Endpoint WebSocket onde cada navegador se registra para receber as propagandas.
// Ao conectar, já recebe a última propaganda anunciada.
@ServerEndpoint("/publicidade-ws")
public class PublicidadeWebSocket {

    @OnOpen
    public void aoAbrir(Session navegador) {
        PublicidadeGateway.navegadores.add(navegador);
        String ultimo = PublicidadeGateway.ultimoAviso;
        if (ultimo != null) {
            try {
                synchronized (navegador) {
                    navegador.getBasicRemote().sendText(ultimo);
                }
            } catch (Exception ignored) {
            }
        }
    }

    @OnClose
    public void aoFechar(Session navegador) {
        PublicidadeGateway.navegadores.remove(navegador);
    }

    @OnError
    public void aoFalhar(Session navegador, Throwable erro) {
        PublicidadeGateway.navegadores.remove(navegador);
    }
}
