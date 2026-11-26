# jogo-memoria-rmi

Jogo da memória para 2 jogadores em máquinas diferentes, usando Java RMI (Trabalho 2 de Sistemas Distribuídos).

## Módulos
- **MemoriaComum**: interfaces remotas (`JogoRemoto`, `ClienteCallback`) e utilitário `Rede`. É o "contrato" que servidor e cliente compartilham.
- **MemoriaServidor**: cria o RMI Registry (porta 1099), publica o objeto `JogoMemoria` e guarda o estado oficial da partida.
- **MemoriaCliente**: interface Swing. Busca o jogo no Registry, envia jogadas e recebe as atualizações por callback. As imagens das cartas ficam em `src/main/resources/imagens`.

## Gerar os JARs
Na pasta raiz: `gerar-jars.bat` (ou `mvn clean install`). Os executáveis vão para `dist\`.

## Rodar (com a IDE fechada)
1. Máquina servidor: `rodar-servidor.bat` e anote o IP mostrado.
2. Cada jogador: `rodar-cliente.bat`, digite o nome e o IP do servidor.
3. Firewall: libere o Java (rede privada/pública) nas máquinas. O servidor usa a porta 1099; os clientes recebem callbacks numa porta automática.

Requisito: Java 21 instalado nas máquinas.
