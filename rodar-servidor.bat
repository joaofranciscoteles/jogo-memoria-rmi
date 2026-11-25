@echo off
chcp 65001 > nul
rem Uso: rodar-servidor.bat [IP_DESTA_MAQUINA]   (sem IP, o servidor descobre sozinho)
java -jar "%~dp0MemoriaServidor.jar" %*
pause
