@echo off
chcp 65001 > nul
rem Middleware B. Abre o painel: clique em Ativar nos servicos.
cd /d "%~dp0"
java -jar Chat_Middleware_Service.jar B
