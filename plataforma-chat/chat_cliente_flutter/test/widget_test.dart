import 'package:flutter_test/flutter_test.dart';

import 'package:chat_cliente_flutter/main.dart';

void main() {
  testWidgets('Tela de login aparece', (WidgetTester tester) async {
    await tester.pumpWidget(const AplicativoChat());
    expect(find.text('chat distribuído - Flutter'), findsOneWidget);
    expect(find.text('nickname'), findsOneWidget);
  });
}
