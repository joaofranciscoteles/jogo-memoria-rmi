#!/bin/sh
# Middleware A (principal). Abre o painel: clique em Ativar nos serviços.
cd "$(dirname "$0")"
java -jar Chat_Middleware_Service.jar A
