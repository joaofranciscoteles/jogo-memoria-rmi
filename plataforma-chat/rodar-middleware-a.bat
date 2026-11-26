@echo off
chcp 65001 > nul
rem Middleware A. Abre o painel: clique em Ativar nos servicos.
cd /d "%~dp0"
java -jar Chat_Middleware_Service.jar A
