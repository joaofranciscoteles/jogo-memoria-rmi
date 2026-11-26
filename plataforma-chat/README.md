# plataforma-chat — Trabalho 1 (evolução da plataforma de bate-papo)

Evolução do chat do SD-v4 com banco de dados remoto, protocolo JSON, TLS, cliente Flutter,
publicidade por multicast e dois middlewares (principal e reserva) com replicação e failover.

## Arquitetura

```
 Clientes                         Middlewares (Java)                    Bancos MySQL
 ┌──────────────────────┐  TLS   ┌──────────────────────┐  JDBC   ┌──────────────┐
 │ Desktop Java (Swing) │──JSON─▶│ Middleware A         │────────▶│ Banco A      │
 │ Web (JSP no Tomcat)  │        │ (principal)          │         └──────────────┘
 │ Flutter (Dart)       │        └─────────┬────────────┘
 └──────────┬───────────┘                  │ REPLICAR (TLS, porta 6690)
            │ failover automático          ▼ a cada mensagem
            └ ─ ─ ─ ─ ─ ─ ─ ─ ─ ─▶ ┌──────────────────────┐  JDBC   ┌──────────────┐
                                  │ Middleware B         │────────▶│ Banco B      │
                                  │ (reserva)            │         └──────────────┘
                                  └──────────────────────┘
 Publicidade: middleware ──multicast 239.0.0.10:6668──▶ desktop, Flutter e gateway do Tomcat
              (gateway ──WebSocket──▶ navegadores); a imagem vem por HTTP de /publicidade/ no Tomcat.
```

| Módulo | O que é | Entrada |
| --- | --- | --- |
| `Chat_Middleware_Service` | Middleware (painel Swing). Argumento `A` ou `B` define o papel | `pacote.frmPainelDeControle` |
| `chat_cliente_desktop` | Cliente desktop Java (Swing) | `org.example.frmLogin` |
| `chat_cliente_web` | Cliente web (JSP, Tomcat 11) + gateway multicast→WebSocket + pasta pública de propagandas | `index.jsp` |
| `chat_cliente_flutter` | Cliente em Dart/Flutter (Linux, Windows ou Android) | `lib/main.dart` |
| `banco/criar_banco.sql` | Tabelas `usuarios`, `mensagens`, `propagandas` e usuário remoto `chat` | — |
| `seguranca/gerar-certificado` | Gera chaves e certificados TLS | — |

## Requisitos atendidos (onde está no código)

1. **Banco remoto** — `Banco.java` (middleware). O arquivo `envios.txt` foi eliminado; cada middleware grava no seu MySQL (`banco.a.url` / `banco.b.url`). O histórico e os usuários sobrevivem a reinícios.
2. **JSON** — `Protocolo.java` (middleware), `Conexao.java` (desktop), `MiddlewareCliente.java` (web), `conexao.dart` (Flutter). Uma linha JSON por pedido/resposta. Campos: `tipo`, `id` (UUID), `remetente`, `destinatario`, `plataforma`, `cor`, `avatar`, `modo`, `conteudo`, `dataHora`, `middleware`. Tipos: `ENVIAR`, `LISTAR`, `HISTORICO`, `CONFIRMACAO`, `ERRO`, `REPLICAR`, `PING`/`PONG`, `LOG`, `PUBLICIDADE`.
3. **Criptografia** — TLS 1.3/1.2 (`Seguranca.java`). Chave privada só no middleware (`middleware.p12`); clientes Java confiam em `confianca.p12`; o Flutter confia em `assets/middleware.pem` e, se o IP não constar no certificado, aceita só aquele certificado exato (*pinning*). No teste, a sessão negociou `TLS_AES_256_GCM_SHA384`.
4. **Cliente em outra linguagem** — `chat_cliente_flutter` (Dart), sockets TLS "brutos", portas do Serviço Terceiros (6681/6682).
5. **Publicidade** — `publicidadeThreads.java` sorteia da tabela `propagandas` e envia o aviso multicast a cada `publicidade.intervalo` segundos; `Publicidade.java` (desktop), `publicidade.dart` (Flutter), `PublicidadeGateway.java` + `PublicidadeWebSocket.java` + `topo.jsp` (web).
6. **Várias instâncias** — cada cliente é independente; abra quantas janelas/abas quiser.
7. **Replicação e failover** — `recepcaoThreads.processarEnvio` grava no banco local, replica de forma síncrona no parceiro e só depois confirma ao cliente. `replicacaoThreads` recebe réplicas (`INSERT IGNORE` pelo UUID, então não há duplicatas) e reenvia pendentes a cada 5 s, nos dois sentidos. Os clientes tentam o A e, se falhar na conexão inicial ou durante o uso, passam sozinhos para o B. O B só anuncia publicidade quando o A não responde.

## Portas

| Serviço (botão do painel) | Porta |
| --- | --- |
| Desktop: envio de histórico / recepção de mensagens | 6661 / 6662 |
| Web | 6671 / 6672 |
| Terceiros (Flutter) | 6681 / 6682 |
| Replicação (liga sozinho ao abrir o painel) | 6690 |
| Logs | 6660 |
| Publicidade (multicast UDP) | 239.0.0.10:6668 |
| Tomcat | 8080 |
| MySQL | 3306 |

## Implantação (sem IDE)

Exemplo com 3 computadores (ajuste os IPs):

| Host | IP | Executa |
| --- | --- | --- |
| PC1 | 192.168.0.10 | Middleware A + MySQL (Banco A) + Tomcat |
| PC2 | 192.168.0.11 | Middleware B + MySQL (Banco B) + clientes |
| PC3 / celular | — | clientes desktop, web (navegador) e Flutter |

1. **Certificado** (uma vez, em qualquer máquina): `seguranca/gerar-certificado.sh 192.168.0.10 192.168.0.11` (Windows: `.bat`). Use os mesmos arquivos em todos os hosts.
2. **Pacotes**: `./gerar-pacotes.sh` (ou `gerar-pacotes.bat`). Saída:
   - `dist/servidor/` → copie para PC1 e PC2.
   - `dist/cliente/` → copie para os computadores dos clientes (não leva a chave privada).
3. **Configuração**: edite `chat.properties` (o mesmo conteúdo em todos os hosts): `middleware.a.ip`, `middleware.b.ip`, `banco.a.url`, `banco.b.url`, `servidor.web`. Se o multicast escolher a placa errada, informe `multicast.interface` (ex.: `wlp0s20f3`).
4. **Bancos** (PC1 e PC2): `mysql -u root -p < criar_banco.sql`; no `mysqld.cnf`, `bind-address = 0.0.0.0`; libere a porta 3306.
5. **Tomcat** (PC1): copie `chat_cliente_web.war` para `webapps/` e `chat.properties` + `seguranca/confianca.p12` para `conf/`. Inicie com `bin/startup.sh`.
6. **Middlewares**: PC1 `rodar-middleware-a`, PC2 `rodar-middleware-b`. Em cada painel clique em **Ativar** em Desktop, Web, Terceiros, Publicitário e Logs (a Replicação já liga sozinha).
7. **Clientes**:
   - Desktop: `rodar-cliente-desktop` (lê `chat.properties` e `seguranca/confianca.p12` da própria pasta).
   - Web: `http://192.168.0.10:8080/chat_cliente_web/`.
   - Flutter: `dist/cliente/flutter/chat_cliente_flutter` (Linux) ou o APK (`cd chat_cliente_flutter && flutter build apk`). Na tela de login informe os IPs de A e B e o servidor web.
8. **Firewall**: libere Java nas portas acima e o UDP 6668 (multicast).

### Teste numa máquina só
Rode A e B no mesmo computador com `middleware.b.deslocamento=100` (as portas do B viram 6761, 6762, 6790...) e bancos diferentes em `banco.a.url` / `banco.b.url` (ex.: dois contêineres MySQL nas portas 3307 e 3308). No Flutter, preencha o mesmo deslocamento na tela de login.

## Roteiro da demonstração (videoaula)
1. Mostrar os dois painéis (título indica A/B e IP) e os bancos vazios.
2. Abrir 2 desktop, 2 web e 2 Flutter; conversar entre todos (cada mensagem mostra `[PLATAFORMA via A]`).
3. `SELECT * FROM chat.mensagens` nos dois bancos: as mesmas linhas, `replicada = 1`.
4. Wireshark na porta 6662: só aparece o handshake TLS e dados cifrados.
5. Propaganda trocando ao mesmo tempo em todos os clientes.
6. Fechar o middleware A: os clientes mostram "middleware B" e a conversa continua; a publicidade continua (agora enviada pelo B).
7. Religar o A: o console do B mostra "pendente ... sincronizada com A" e o Banco A recebe o que perdeu.

## Limitações conhecidas
- Roteadores e hotspots podem bloquear multicast entre Wi-Fi e cabo; teste antes da gravação. No Android o app pede `MulticastLock`, mas alguns aparelhos ainda filtram o multicast.
- O cliente web roda no Tomcat, então o failover do web acontece no servidor Tomcat (navegador ↔ Tomcat em HTTP/WebSocket; Tomcat ↔ middleware em TLS).
- Maven 3.8 com o plugin de compilação antigo ignora `maven.compiler.release`; os módulos daqui fixam o `maven-compiler-plugin` 3.14.1.
