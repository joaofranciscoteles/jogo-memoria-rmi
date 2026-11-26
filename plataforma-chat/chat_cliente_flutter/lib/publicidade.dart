// Recebe os avisos de publicidade enviados pelo middleware por MULTICAST (239.0.0.10:6668).
// O aviso traz a URL da imagem; a tela baixa a imagem do servidor Web por HTTP.
import 'dart:convert';
import 'dart:io';

class ReceptorPublicidade {
  ReceptorPublicidade({required this.aoReceberUrl, this.grupo = '239.0.0.10', this.porta = 6668});

  final void Function(String url) aoReceberUrl;
  final String grupo;
  final int porta;
  RawDatagramSocket? _socket;

  Future<void> iniciar() async {
    final socket = await RawDatagramSocket.bind(InternetAddress.anyIPv4, porta, reuseAddress: true);
    _socket = socket;
    socket.joinMulticast(InternetAddress(grupo), await _interfaceMulticast());
    socket.listen((evento) {
      if (evento != RawSocketEvent.read) return;
      final pacote = socket.receive();
      if (pacote == null) return;
      try {
        final aviso = jsonDecode(utf8.decode(pacote.data)) as Map<String, dynamic>;
        final url = aviso['url'] as String? ?? '';
        if (aviso['tipo'] == 'PUBLICIDADE' && (url.startsWith('http://') || url.startsWith('https://'))) {
          aoReceberUrl(url);
        }
      } catch (_) {
        // pacote que não é JSON do protocolo: ignora
      }
    });
  }

  // Primeira placa física com IPv4 (ignora loopback, Docker e placas virtuais)
  Future<NetworkInterface?> _interfaceMulticast() async {
    final placas = await NetworkInterface.list(type: InternetAddressType.IPv4);
    for (final placa in placas) {
      final nome = placa.name.toLowerCase();
      if (nome.startsWith('docker') || nome.startsWith('veth') || nome.startsWith('br-') ||
          nome.startsWith('virbr') || nome.startsWith('vmnet') || nome == 'lo') {
        continue;
      }
      return placa;
    }
    return null;
  }

  void parar() => _socket?.close();
}
