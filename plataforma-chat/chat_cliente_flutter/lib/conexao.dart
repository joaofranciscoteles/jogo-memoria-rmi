// Comunicação do cliente Flutter com o middleware.
//
// - TLS: SecureSocket confiando SOMENTE no certificado do middleware (assets/middleware.pem).
// - JSON: um pedido e uma resposta por conexão, cada um em uma linha (mesmo protocolo
//   dos clientes Java desktop e web).
// - Failover: conhece os middlewares A e B; tenta o atual e, se falhar, troca para o outro.
import 'dart:async';
import 'dart:convert';
import 'dart:io';

import 'package:flutter/services.dart' show rootBundle;

class Configuracao {
  Configuracao({
    required this.ipA,
    required this.ipB,
    required this.deslocamentoB,
    required this.servidorWeb,
  });

  final String ipA;
  final String ipB;
  final int deslocamentoB; // só para testar A e B na mesma máquina
  final String servidorWeb; // ex.: http://192.168.0.10:8080/chat_cliente_web
}

class Conexao {
  // Portas do "Serviço Terceiros" do middleware
  static const int portaRecepcao = 6682; // ENVIAR
  static const int portaEnvio = 6681; // LISTAR
  static const int portaLogs = 6660;

  Conexao(this.config);

  final Configuracao config;
  final List<String> _papeis = const ['A', 'B'];
  int _atual = 0; // começa sempre pelo principal (A)
  SecurityContext? _contexto;
  String _pemConfiavel = '';

  String get middlewareAtual => _papeis[_atual];

  Future<void> _prepararTls() async {
    if (_contexto != null) return;
    _pemConfiavel = await rootBundle.loadString('assets/middleware.pem');
    _contexto = SecurityContext(withTrustedRoots: false)
      ..setTrustedCertificatesBytes(utf8.encode(_pemConfiavel));
  }

  String _normalizar(String pem) => pem.replaceAll(RegExp(r'\s'), '');

  /// Envia o pedido ao middleware atual; se falhar, tenta o outro (failover automático).
  Future<Map<String, dynamic>> requisitar(Map<String, dynamic> pedido, int portaBase) async {
    await _prepararTls();
    Object? ultimoErro;
    for (var tentativa = 0; tentativa < _papeis.length; tentativa++) {
      final indice = _atual;
      try {
        return await _requisitarEm(indice, pedido, portaBase);
      } catch (e) {
        ultimoErro = e;
        if (_atual == indice) {
          _atual = (indice + 1) % _papeis.length;
        }
      }
    }
    throw ultimoErro ?? StateError('middlewares indisponíveis');
  }

  Future<Map<String, dynamic>> _requisitarEm(int indice, Map<String, dynamic> pedido, int portaBase) async {
    final ip = _papeis[indice] == 'A' ? config.ipA : config.ipB;
    final porta = portaBase + (_papeis[indice] == 'B' ? config.deslocamentoB : 0);
    final socket = await SecureSocket.connect(
      ip,
      porta,
      context: _contexto,
      timeout: const Duration(seconds: 2),
      // O certificado foi emitido sem conhecer todos os IPs da rede; se a verificação de
      // nome falhar, só aceitamos se for EXATAMENTE o certificado distribuído (pinning).
      onBadCertificate: (certificado) => _normalizar(certificado.pem) == _normalizar(_pemConfiavel),
    );
    try {
      // Serialização: Map -> texto JSON em uma linha
      socket.write('${jsonEncode(pedido)}\n');
      await socket.flush();
      // Desserialização: primeira linha recebida -> Map
      final linha = await utf8.decoder
          .bind(socket)
          .transform(const LineSplitter())
          .first
          .timeout(const Duration(seconds: 5));
      return jsonDecode(linha) as Map<String, dynamic>;
    } finally {
      socket.destroy();
    }
  }

  /// Envia o erro ao coletor de logs do middleware (falha silenciosa).
  Future<void> registrarErro(String classeMetodo, Object erro) async {
    try {
      await requisitar({
        'tipo': 'LOG',
        'plataforma': 'FLUTTER',
        'computador': Platform.localHostname,
        'ip': '',
        'classeMetodo': classeMetodo,
        'mensagem': erro.toString(),
      }, portaLogs);
    } catch (_) {}
  }
}
