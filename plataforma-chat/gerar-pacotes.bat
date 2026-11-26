@echo off
chcp 65001 > nul
rem Compila tudo e monta a pasta dist\ para rodar SEM IDE:
rem   dist\servidor -> hosts dos middlewares A/B e do Tomcat
rem   dist\cliente  -> hosts dos clientes desktop (e Flutter Windows, se o Flutter estiver instalado)
cd /d "%~dp0"
set MVN=mvn
where mvn > nul 2>&1 || set MVN="C:\Program Files\netbeans-31-bin\netbeans\java\maven\bin\mvn.cmd"
if not exist seguranca\middleware.p12 call seguranca\gerar-certificado.bat
for %%m in (Chat_Middleware_Service chat_cliente_desktop chat_cliente_web) do (
  pushd %%m
  call %MVN% -q clean package || (echo ERRO ao compilar %%m & popd & pause & exit /b 1)
  popd
)
if exist dist rmdir /s /q dist
mkdir dist\servidor\seguranca dist\cliente\seguranca
copy /Y Chat_Middleware_Service\target\Chat_Middleware_Service.jar dist\servidor\ > nul
copy /Y chat_cliente_web\target\chat_cliente_web.war dist\servidor\ > nul
copy /Y chat.properties dist\servidor\ > nul
copy /Y banco\criar_banco.sql dist\servidor\ > nul
copy /Y rodar-middleware-a.bat dist\servidor\ > nul
copy /Y rodar-middleware-b.bat dist\servidor\ > nul
copy /Y seguranca\middleware.p12 dist\servidor\seguranca\ > nul
copy /Y seguranca\confianca.p12 dist\servidor\seguranca\ > nul
copy /Y chat_cliente_desktop\target\chat_client_desktop.jar dist\cliente\ > nul
copy /Y chat.properties dist\cliente\ > nul
copy /Y rodar-cliente-desktop.bat dist\cliente\ > nul
copy /Y seguranca\confianca.p12 dist\cliente\seguranca\ > nul
where flutter > nul 2>&1 && (
  copy /Y seguranca\middleware.pem chat_cliente_flutter\assets\ > nul
  pushd chat_cliente_flutter
  call flutter build windows --release
  popd
  xcopy /E /I /Y chat_cliente_flutter\build\windows\x64\runner\Release dist\cliente\flutter > nul
)
echo Pronto! dist\servidor -^> middlewares/Tomcat; dist\cliente -^> clientes.
pause
