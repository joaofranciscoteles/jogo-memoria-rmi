#!/bin/sh
# Cliente desktop Java (lê chat.properties e seguranca/confianca.p12 desta pasta)
cd "$(dirname "$0")"
java -jar chat_client_desktop.jar
