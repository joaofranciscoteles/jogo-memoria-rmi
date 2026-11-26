#!/bin/sh
# Gera o par de chaves TLS do middleware e os arquivos de confiança dos clientes.
# Uso: ./gerar-certificado.sh [IP_MIDDLEWARE_A] [IP_MIDDLEWARE_B]
#   middleware.p12 -> chave privada + certificado (SOMENTE nos hosts dos middlewares)
#   confianca.p12  -> só o certificado público (clientes Java: desktop e Tomcat)
#   middleware.pem -> só o certificado público (cliente Flutter: assets/)
cd "$(dirname "$0")"
SENHA=sdchat2026
SAN="dns:localhost,ip:127.0.0.1"
[ -n "$1" ] && SAN="$SAN,ip:$1"
[ -n "$2" ] && SAN="$SAN,ip:$2"
rm -f middleware.p12 confianca.p12 middleware.pem
keytool -genkeypair -alias middleware -keyalg EC -groupname secp256r1 -sigalg SHA256withECDSA \
  -validity 365 -dname "CN=Middleware Chat SD, OU=Engenharia de Computacao, O=UFCI, C=BR" \
  -ext "SAN=$SAN" -keystore middleware.p12 -storetype PKCS12 -storepass $SENHA -keypass $SENHA
keytool -exportcert -rfc -alias middleware -keystore middleware.p12 -storepass $SENHA -file middleware.pem
keytool -importcert -noprompt -alias middleware -file middleware.pem \
  -keystore confianca.p12 -storetype PKCS12 -storepass $SENHA
cp middleware.pem ../chat_cliente_flutter/assets/middleware.pem 2>/dev/null
echo "Pronto: middleware.p12, confianca.p12 e middleware.pem gerados em $(pwd)"
