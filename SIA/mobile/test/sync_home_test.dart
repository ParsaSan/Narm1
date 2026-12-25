import 'dart:async';

import 'package:flutter/material.dart';
import 'package:flutter_test/flutter_test.dart';
import 'package:mobile/features/auth/state/auth_controller.dart';
import 'package:mobile/features/sync/sync_home.dart';
import 'package:shared_preferences/shared_preferences.dart';

void main() {
  setUp(() async {
    SharedPreferences.setMockInitialValues({
      'auth_token': 'test',
      'auth_user_id': 12,
      'auth_role': 'STUDENT',
    });
    await authController.restoreSession();
  });

  Widget home(Future<Map<String, dynamic>> Function() fetch,
          {bool fresh = true}) =>
      MaterialApp(
        home: SyncHome(
          freshLogin: fresh,
          fetch: fetch,
          child: const Text('dashboard'),
        ),
      );

  testWidgets('idle race, partial failure and repeat login', (tester) async {
    var calls = 0;
    Future<Map<String, dynamic>> fetch() async {
      calls++;
      return {
        'lmsStatus': calls == 1 ? 'IDLE' : 'SUCCESS',
        'erpStatus': calls == 1 ? 'IDLE' : 'FAILED',
      };
    }

    await tester.pumpWidget(home(fetch));
    await tester.pump();
    expect(find.text('dashboard'), findsNothing);
    for (var i = 0; i < 3; i++) {
      await tester.pump(const Duration(seconds: 1));
      await tester.pump();
    }
    expect(find.text('dashboard'), findsOneWidget);
    expect(find.text('ERP — به‌روزرسانی انجام نشد'), findsOneWidget);
    expect(find.text('LMS — به‌روز شد'), findsOneWidget);
    await tester.pumpWidget(const SizedBox());
    await tester.pumpWidget(home(fetch));
    await tester.pump();
    expect(find.text('dashboard'), findsOneWidget);
    await tester.pumpWidget(const SizedBox());
  });

  testWidgets('restore stays usable and logout cancels polling', (tester) async {
    final pending = Completer<Map<String, dynamic>>();
    var calls = 0;
    await tester.pumpWidget(home(() {
      calls++;
      return pending.future;
    }, fresh: false));
    await tester.pump();
    expect(find.text('dashboard'), findsOneWidget);
    authController.logout();
    pending.complete({'lmsStatus': 'IN_PROGRESS', 'erpStatus': 'IDLE'});
    await tester.pump();
    await tester.pump(const Duration(seconds: 2));
    expect(calls, 1);
    expect(find.byType(LinearProgressIndicator), findsNothing);
  });
}
