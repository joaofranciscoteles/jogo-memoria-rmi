@echo off
chcp 65001 > nul
rem Gera o par de chaves TLS do middleware e os arquivos de confiança dos clientes.
rem Uso: gerar-certificado.bat [IP_MIDDLEWARE_A] [IP_MIDDLEWARE_B]
cd /d "%~dp0"
set SENHA=sdchat2026
set SAN=dns:localhost,ip:127.0.0.1
if not "%~1"=="" set SAN=%SAN%,ip:%~1
if not "%~2"=="" set SAN=%SAN%,ip:%~2
del /q middleware.p12 confianca.p12 middleware.pem 2> nul
keytool -genkeypair -alias middleware -keyalg EC -groupname secp256r1 -sigalg SHA256withECDSA -validity 365 -dname "CN=Middleware Chat SD, OU=Engenharia de Computacao, O=UFCI, C=BR" -ext "SAN=%SAN%" -keystore middleware.p12 -storetype PKCS12 -storepass %SENHA% -keypass %SENHA%
keytool -exportcert -rfc -alias middleware -keystore middleware.p12 -storepass %SENHA% -file middleware.pem
keytool -importcert -noprompt -alias middleware -file middleware.pem -keystore confianca.p12 -storetype PKCS12 -storepass %SENHA%
copy /Y middleware.pem ..\chat_cliente_flutter\assets\middleware.pem > nul 2>&1
echo Pronto: middleware.p12, confianca.p12 e middleware.pem gerados.
pause
