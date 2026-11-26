# chat_cliente_flutter

Cliente da plataforma de bate-papo em Dart/Flutter (linguagem diferente de Java).
Usa o mesmo protocolo dos clientes Java: uma linha JSON por pedido/resposta sobre TLS,
portas do Serviço Terceiros (6681/6682), failover A → B e publicidade por multicast.

- `lib/main.dart` — tela de login (nickname, cor, avatar, IPs dos middlewares e servidor web)
- `lib/tela_chat.dart` — conversa, envio de mensagens/GIFs e área de publicidade
- `lib/conexao.dart` — SecureSocket (TLS), JSON e failover
- `lib/publicidade.dart` — recebimento do multicast

Antes de compilar, gere o certificado (`../seguranca/gerar-certificado.sh`), que copia
`middleware.pem` para `assets/`. Depois: `flutter build linux`, `flutter build windows` ou `flutter build apk`.
