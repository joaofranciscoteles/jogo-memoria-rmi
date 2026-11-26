@echo off
chcp 65001 > nul
rem Uso: rodar-cliente.bat [IP_DO_SERVIDOR]
java -jar "%~dp0MemoriaCliente.jar" %*
