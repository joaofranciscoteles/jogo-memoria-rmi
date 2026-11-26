// Cliente Flutter (Dart) da plataforma de bate-papo: o "terceiro tipo de cliente"
// em linguagem diferente de Java. Conversa com o mesmo middleware dos clientes Java,
// usando o mesmo protocolo JSON sobre TLS.
import 'package:material_ui/material_ui.dart';

import 'conexao.dart';
import 'tela_chat.dart';

void main() {
  runApp(const AplicativoChat());
}

class AplicativoChat extends StatelessWidget {
  const AplicativoChat({super.key});

  @override
  Widget build(BuildContext context) {
    return MaterialApp(
      title: 'Chat distribuído - Flutter',
      debugShowCheckedModeBanner: false,
      theme: ThemeData(colorScheme: ColorScheme.fromSeed(seedColor: const Color(0xFF25D366))),
      home: const TelaLogin(),
    );
  }
}

class TelaLogin extends StatefulWidget {
  const TelaLogin({super.key});

  @override
  State<TelaLogin> createState() => _TelaLoginState();
}

class _TelaLoginState extends State<TelaLogin> {
  final _nickname = TextEditingController();
  final _ipA = TextEditingController(text: '127.0.0.1');
  final _ipB = TextEditingController(text: '127.0.0.1');
  final _deslocamentoB = TextEditingController(text: '0');
  final _servidorWeb = TextEditingController(text: 'http://127.0.0.1:8080/chat_cliente_web');
  String _cor = 'navy';
  String _avatar = 'manIcon.png';

  static const _cores = {'navy': 'Azul', 'red': 'Vermelho', 'black': 'Preto'};
  static const _avatares = ['manIcon.png', 'woman.png', 'neutralIcon.png'];

  void _entrar() {
    final nickname = _nickname.text.trim();
    if (nickname.isEmpty || nickname.length > 40) {
      ScaffoldMessenger.of(context).showSnackBar(
        const SnackBar(content: Text('Informe um nickname de 1 a 40 caracteres.')),
      );
      return;
    }
    final config = Configuracao(
      ipA: _ipA.text.trim(),
      ipB: _ipB.text.trim(),
      deslocamentoB: int.tryParse(_deslocamentoB.text.trim()) ?? 0,
      servidorWeb: _servidorWeb.text.trim().replaceAll(RegExp(r'/+$'), ''),
    );
    Navigator.of(context).pushReplacement(MaterialPageRoute(
      builder: (_) => TelaChat(
        conexao: Conexao(config),
        nickname: nickname,
        cor: _cor,
        avatar: _avatar,
      ),
    ));
  }

  @override
  Widget build(BuildContext context) {
    return Scaffold(
      appBar: AppBar(title: const Text('chat distribuído - Flutter')),
      body: Center(
        child: ConstrainedBox(
          constraints: const BoxConstraints(maxWidth: 520),
          child: ListView(
            padding: const EdgeInsets.all(20),
            children: [
              TextField(
                controller: _nickname,
                maxLength: 40,
                decoration: const InputDecoration(labelText: 'nickname'),
                onSubmitted: (_) => _entrar(),
              ),
              const SizedBox(height: 8),
              const Text('cor', style: TextStyle(fontWeight: FontWeight.bold)),
              Wrap(
                spacing: 8,
                children: [
                  for (final entrada in _cores.entries)
                    ChoiceChip(
                      label: Text(entrada.value, style: TextStyle(color: corDoNome(entrada.key))),
                      selected: _cor == entrada.key,
                      onSelected: (_) => setState(() => _cor = entrada.key),
                    ),
                ],
              ),
              const SizedBox(height: 12),
              const Text('avatar', style: TextStyle(fontWeight: FontWeight.bold)),
              Wrap(
                spacing: 8,
                children: [
                  for (final avatar in _avatares)
                    ChoiceChip(
                      label: Image.network('${_servidorWeb.text.trim()}/figurinhas/$avatar',
                          width: 30, height: 30,
                          errorBuilder: (_, _, _) => Text(avatar.replaceAll('.png', ''))),
                      selected: _avatar == avatar,
                      onSelected: (_) => setState(() => _avatar = avatar),
                    ),
                ],
              ),
              const Divider(height: 32),
              const Text('Rede', style: TextStyle(fontWeight: FontWeight.bold)),
              TextField(controller: _ipA, decoration: const InputDecoration(labelText: 'IP do middleware A (principal)')),
              TextField(controller: _ipB, decoration: const InputDecoration(labelText: 'IP do middleware B (reserva)')),
              TextField(
                controller: _deslocamentoB,
                keyboardType: TextInputType.number,
                decoration: const InputDecoration(labelText: 'Deslocamento das portas do B (0 se A e B em hosts diferentes)'),
              ),
              TextField(
                controller: _servidorWeb,
                decoration: const InputDecoration(labelText: 'Servidor web (figurinhas e propagandas)'),
                onChanged: (_) => setState(() {}),
              ),
              const SizedBox(height: 20),
              FilledButton(onPressed: _entrar, child: const Text('entrar')),
            ],
          ),
        ),
      ),
    );
  }
}

Color corDoNome(String nome) {
  switch (nome) {
    case 'navy':
    case 'darkblue':
      return const Color(0xFF000080);
    case 'red':
    case 'tomato':
      return const Color(0xFFE53935);
    default:
      return const Color(0xFF000000);
  }
}
