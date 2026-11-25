@echo off
chcp 65001 > nul
rem Compila os 3 projetos e junta tudo o que precisa para rodar na pasta dist\
set MVN=mvn
where mvn > nul 2>&1 || set MVN="C:\Program Files\netbeans-31-bin\netbeans\java\maven\bin\mvn.cmd"
call %MVN% -q clean install || (echo ERRO na compilacao & pause & exit /b 1)
if not exist "%~dp0dist" mkdir "%~dp0dist"
copy /Y "%~dp0MemoriaServidor\target\MemoriaServidor.jar" "%~dp0dist\" > nul
copy /Y "%~dp0MemoriaCliente\target\MemoriaCliente.jar" "%~dp0dist\" > nul
copy /Y "%~dp0rodar-servidor.bat" "%~dp0dist\" > nul
copy /Y "%~dp0rodar-cliente.bat" "%~dp0dist\" > nul
echo Pronto! Copie a pasta dist\ para as outras maquinas.
pause
