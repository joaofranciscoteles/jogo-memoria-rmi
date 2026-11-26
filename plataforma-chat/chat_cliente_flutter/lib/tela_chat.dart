// Tela de conversa: mostra o histórico (pedido LISTAR a cada 2 s), envia mensagens
// (pedido ENVIAR) e exibe a publicidade sincronizada recebida por multicast.
import 'dart:async';
import 'dart:math';

import 'package:material_ui/material_ui.dart';

import 'conexao.dart';
import 'main.dart' show corDoNome;
import 'publicidade.dart';

class TelaChat extends StatefulWidget {
  const TelaChat({
    super.key,
    required this.conexao,
    required this.nickname,
    required this.cor,
    required this.avatar,
  });

  final Conexao conexao;
  final String nickname;
  final String cor;
  final String avatar;

  @override
  State<TelaChat> createState() => _TelaChatState();
}

class _TelaChatState extends State<TelaChat> {
  final _texto = TextEditingController();
  final _rolagem = ScrollController();
  List<Map<String, dynamic>> _mensagens = [];
  String _modo = 'Fala';
  bool _conectado = false;
  String _status = 'Conectando...';
  String? _urlPublicidade;
  Timer? _timer;
  late final ReceptorPublicidade _publicidade;

  static const _gifs = ['coracao.gif', 'dinheiro.gif', 'beijo.gif'];

  @override
  void initState() {
    super.initState();
    _atualizar();
    _timer = Timer.periodic(const Duration(seconds: 2), (_) => _atualizar());
    _publicidade = ReceptorPublicidade(aoReceberUrl: (url) {
      if (mounted) setState(() => _urlPublicidade = url);
    });
    _publicidade.iniciar().catchError((Object e) {
      widget.conexao.registrarErro('TelaChat:publicidade', e);
    });
  }

  @override
  void dispose() {
    _timer?.cancel();
    _publicidade.parar();
    super.dispose();
  }

  Future<void> _atualizar() async {
    try {
      final resposta = await widget.conexao.requisitar(
        {'tipo': 'LISTAR', 'remetente': widget.nickname},
        Conexao.portaEnvio,
      );
      if (!mounted) return;
      final lista = (resposta['mensagens'] as List? ?? []).cast<Map<String, dynamic>>();
      final mudou = lista.length != _mensagens.length ||
          (lista.isNotEmpty && lista.last['id'] != _mensagens.last['id']);
      setState(() {
        _mensagens = lista;
        _conectado = true;
        _status = 'Conectado ao middleware ${widget.conexao.middlewareAtual} (TLS) — ${widget.nickname}';
      });
      if (mudou) _rolarParaFim();
    } catch (e) {
      if (!mounted) return;
      setState(() {
        _conectado = false;
        _status = 'Middlewares A e B indisponíveis — tentando novamente...';
      });
    }
  }

  void _rolarParaFim() {
    WidgetsBinding.instance.addPostFrameCallback((_) {
      if (_rolagem.hasClients) _rolagem.jumpTo(_rolagem.position.maxScrollExtent);
    });
  }

  String _uuid() {
    final r = Random.secure();
    final b = List<int>.generate(16, (_) => r.nextInt(256));
    b[6] = (b[6] & 0x0f) | 0x40; // versão 4
    b[8] = (b[8] & 0x3f) | 0x80; // variante RFC 4122
    final h = b.map((x) => x.toRadixString(16).padLeft(2, '0')).join();
    return '${h.substring(0, 8)}-${h.substring(8, 12)}-${h.substring(12, 16)}-${h.substring(16, 20)}-${h.substring(20)}';
  }

  Future<void> _enviar(String modo, String conteudo) async {
    if (conteudo.trim().isEmpty) return;
    final pedido = {
      'tipo': 'ENVIAR',
      'id': _uuid(), // identificador único: o middleware nunca grava o mesmo id duas vezes
      'remetente': widget.nickname,
      'destinatario': 'TODOS',
      'plataforma': 'FLUTTER',
      'cor': widget.cor,
      'avatar': widget.avatar,
      'modo': modo,
      'conteudo': conteudo.trim(),
      'dataHora': DateTime.now().toIso8601String(),
    };
    try {
      final resposta = await widget.conexao.requisitar(pedido, Conexao.portaRecepcao);
      if (resposta['tipo'] == 'ERRO' && mounted) {
        ScaffoldMessenger.of(context).showSnackBar(SnackBar(content: Text('Mensagem recusada: ${resposta['motivo']}')));
      }
      _atualizar();
    } catch (e) {
      widget.conexao.registrarErro('TelaChat:enviar', e);
      if (mounted) {
        ScaffoldMessenger.of(context).showSnackBar(const SnackBar(content: Text('Não foi possível enviar (servidor indisponível).')));
      }
    }
  }

  void _enviarTexto() {
    final texto = _texto.text.replaceAll(':-)', '😁').replaceAll(';-)', '😜').replaceAll(':-(', '😔');
    _texto.clear();
    _enviar(_modo, texto);
  }

  String _arquivoSeguro(String? nome, String padrao) =>
      nome != null && RegExp(r'^[A-Za-z0-9_.-]{1,60}$').hasMatch(nome) ? nome : padrao;

  Widget _mensagem(Map<String, dynamic> m) {
    final figurinhas = '${widget.conexao.config.servidorWeb}/figurinhas/';
    final conteudo = m['conteudo'] as String? ?? '';
    final Widget corpo;
    switch (m['modo']) {
      case 'Grita':
        corpo = Text.rich(TextSpan(children: [
          const TextSpan(text: 'GRITA: ', style: TextStyle(fontWeight: FontWeight.bold, decoration: TextDecoration.underline)),
          TextSpan(text: conteudo.toUpperCase(), style: const TextStyle(color: Color(0xFFFF6347), fontSize: 18)),
        ]));
      case 'Xinga':
        corpo = Text.rich(TextSpan(children: [
          const TextSpan(text: 'xinga: ', style: TextStyle(fontStyle: FontStyle.italic)),
          TextSpan(text: '${conteudo.toUpperCase()}!!!!!',
              style: const TextStyle(color: Color(0xFFE53935), fontSize: 20, fontWeight: FontWeight.bold)),
        ]));
      case 'Gif':
        corpo = Column(crossAxisAlignment: CrossAxisAlignment.start, children: [
          const Text('Envia:', style: TextStyle(fontWeight: FontWeight.bold)),
          Image.network('${figurinhas}gifs/${_arquivoSeguro(conteudo, 'coracao.gif')}', height: 90,
              errorBuilder: (_, _, _) => const Icon(Icons.broken_image)),
        ]);
      default:
        corpo = Text.rich(TextSpan(children: [
          const TextSpan(text: 'Fala: ', style: TextStyle(fontWeight: FontWeight.bold)),
          TextSpan(text: conteudo),
        ]));
    }
    return Padding(
      padding: const EdgeInsets.symmetric(vertical: 4, horizontal: 8),
      child: Row(crossAxisAlignment: CrossAxisAlignment.start, children: [
        Image.network('$figurinhas${_arquivoSeguro(m['avatar'] as String?, 'neutralIcon.png')}',
            width: 28, height: 28, errorBuilder: (_, _, _) => const Icon(Icons.person)),
        const SizedBox(width: 6),
        Expanded(
          child: Column(crossAxisAlignment: CrossAxisAlignment.start, children: [
            Text.rich(TextSpan(children: [
              TextSpan(text: '${m['remetente']} ',
                  style: TextStyle(color: corDoNome(m['cor'] as String? ?? ''), fontWeight: FontWeight.bold)),
              TextSpan(text: '[${m['plataforma']} via ${m['middleware']}]',
                  style: const TextStyle(color: Color(0xFF888888), fontSize: 11)),
            ])),
            corpo,
          ]),
        ),
      ]),
    );
  }

  Widget _areaPublicidade() {
    return Card(
      child: SizedBox(
        width: 260,
        height: 220,
        child: Column(children: [
          const Padding(padding: EdgeInsets.all(4), child: Text('Publicidade', style: TextStyle(fontWeight: FontWeight.bold))),
          Expanded(
            child: _urlPublicidade == null
                ? const Center(child: Text('Aguardando publicidade...'))
                : Image.network(_urlPublicidade!, key: ValueKey(_urlPublicidade), fit: BoxFit.contain,
                    gaplessPlayback: true, errorBuilder: (_, _, _) => const Icon(Icons.broken_image)),
          ),
        ]),
      ),
    );
  }

  Widget _barraEnvio() {
    return Padding(
      padding: const EdgeInsets.all(8),
      child: Row(children: [
        Expanded(
          child: TextField(
            controller: _texto,
            maxLength: 500,
            decoration: const InputDecoration(labelText: 'Mensagem', counterText: ''),
            onSubmitted: (_) => _enviarTexto(),
          ),
        ),
        const SizedBox(width: 8),
        DropdownButton<String>(
          value: _modo,
          items: const [
            DropdownMenuItem(value: 'Fala', child: Text('Fala')),
            DropdownMenuItem(value: 'Grita', child: Text('Grita')),
            DropdownMenuItem(value: 'Xinga', child: Text('Xinga')),
          ],
          onChanged: (v) => setState(() => _modo = v ?? 'Fala'),
        ),
        PopupMenuButton<String>(
          tooltip: 'Enviar GIF',
          icon: const Icon(Icons.gif_box),
          enabled: _conectado,
          onSelected: (gif) => _enviar('Gif', gif),
          itemBuilder: (_) => [
            for (final gif in _gifs)
              PopupMenuItem(
                value: gif,
                child: Image.network('${widget.conexao.config.servidorWeb}/figurinhas/gifs/$gif', height: 50,
                    errorBuilder: (_, _, _) => Text(gif)),
              ),
          ],
        ),
        FilledButton(onPressed: _conectado ? _enviarTexto : null, child: const Text('Enviar')),
      ]),
    );
  }

  @override
  Widget build(BuildContext context) {
    final conversa = _conectado || _mensagens.isNotEmpty
        ? ListView.builder(
            controller: _rolagem,
            itemCount: _mensagens.length,
            itemBuilder: (_, i) => _mensagem(_mensagens[i]),
          )
        : const Center(child: Text('Servidor em manutenção', style: TextStyle(fontSize: 22)));

    return Scaffold(
      appBar: AppBar(title: Text('Chat — middleware ${widget.conexao.middlewareAtual}')),
      body: LayoutBuilder(builder: (context, limites) {
        final largo = limites.maxWidth > 760;
        final corpo = Column(children: [Expanded(child: conversa), _barraEnvio()]);
        return Column(children: [
          Expanded(
            child: largo
                ? Row(crossAxisAlignment: CrossAxisAlignment.start, children: [Expanded(child: corpo), _areaPublicidade()])
                : Column(children: [_areaPublicidade(), Expanded(child: corpo)]),
          ),
          Container(
            width: double.infinity,
            color: _conectado ? const Color(0xFFE8F5E9) : const Color(0xFFFFEBEE),
            padding: const EdgeInsets.all(6),
            child: Text(_status),
          ),
        ]);
      }),
    );
  }
}
