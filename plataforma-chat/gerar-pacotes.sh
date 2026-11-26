#!/bin/sh
# Compila tudo e monta a pasta dist/ para rodar SEM IDE:
#   dist/servidor -> hosts dos middlewares A/B e do Tomcat
#   dist/cliente  -> hosts dos clientes desktop (e Flutter Linux, se o Flutter estiver instalado)
set -e
cd "$(dirname "$0")"
[ -f seguranca/middleware.p12 ] || ./seguranca/gerar-certificado.sh
for modulo in Chat_Middleware_Service chat_cliente_desktop chat_cliente_web; do
  (cd "$modulo" && mvn -q clean package)
done
rm -rf dist && mkdir -p dist/servidor/seguranca dist/cliente/seguranca
cp Chat_Middleware_Service/target/Chat_Middleware_Service.jar chat_cliente_web/target/chat_cliente_web.war \
   chat.properties banco/criar_banco.sql rodar-middleware-a.* rodar-middleware-b.* dist/servidor/
cp seguranca/middleware.p12 seguranca/confianca.p12 dist/servidor/seguranca/
cp chat_cliente_desktop/target/chat_client_desktop.jar chat.properties rodar-cliente-desktop.* dist/cliente/
cp seguranca/confianca.p12 dist/cliente/seguranca/
if command -v flutter > /dev/null; then
  cp seguranca/middleware.pem chat_cliente_flutter/assets/
  (cd chat_cliente_flutter && flutter build linux --release > /dev/null && cp -r build/linux/x64/release/bundle ../dist/cliente/flutter)
fi
echo "Pronto! dist/servidor -> middlewares/Tomcat; dist/cliente -> clientes."
