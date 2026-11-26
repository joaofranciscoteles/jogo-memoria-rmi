@echo off
chcp 65001 > nul
rem Cliente desktop Java (le chat.properties e seguranca\confianca.p12 desta pasta)
cd /d "%~dp0"
java -jar chat_client_desktop.jar
