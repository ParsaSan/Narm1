import 'package:flutter/material.dart';
import 'package:flutter_test/flutter_test.dart';
import 'package:mobile/features/auth/state/auth_controller.dart';
import 'package:mobile/features/notifications/inbox.dart';
import 'package:mobile/features/notifications/store.dart';
import 'package:shared_preferences/shared_preferences.dart';

class CountingInbox extends SampleInbox {
  int calls = 0;
  @override
  Future<int> count() {
    calls++;
    return super.count();
  }
}

void main() {
  test('defaults, settings and read operations', () async {
    final store = SampleInbox();
    expect(await store.settings(), (day: true, hour: true));
    await store.save((day: false, hour: true));
    expect(await store.settings(), (day: false, hour: true));
    await store.mark(1);
    await store.mark(1);
    expect(await store.count(), 1);
    await store.mark(null);
    expect(await store.count(), 0);
  });

  testWidgets('poll every minute until disposed', (tester) async {
    final store = CountingInbox();
    final counter = InboxCounter(store);
    await tester.pump();
    await tester.pump(const Duration(seconds: 59));
    expect(store.calls, 1);
    await tester.pump(const Duration(seconds: 1));
    expect(store.calls, 2);
    counter.dispose();
    await tester.pump(const Duration(minutes: 2));
    expect(store.calls, 2);
  });

  testWidgets('bell opens inbox, updates badge and disappears on logout', (tester) async {
    SharedPreferences.setMockInitialValues({});
    authController.loginAsDemo();
    await tester.pumpWidget(const MaterialApp(builder: inboxBuilder, home: InboxPreview()));
    await tester.pumpAndSettle();
    expect(find.text('2'), findsOneWidget);
    Future<void> tap(String text) async {
      await tester.tap(find.text(text));
      await tester.pumpAndSettle();
    }
    Future<void> open() async {
      await tester.tap(find.byType(InboxBell));
      await tester.pumpAndSettle();
    }
    await open();
    await tap('تحویل تمرین');
    await tester.pageBack();
    await tester.pumpAndSettle();
    expect(find.text('1'), findsOneWidget);
    await open();
    await tap('خواندن همه');
    await tap('یادآوری پیش از موعد');
    await tap('یک روز قبل');
    expect(tester.widget<SwitchListTile>(find.byType(SwitchListTile).first).value, isFalse);
    await tester.pageBack();
    await tester.pumpAndSettle();
    expect(tester.widget<Badge>(find.byType(Badge)).isLabelVisible, isFalse);
    authController.logout();
    await tester.pumpAndSettle();
    expect(find.byType(Badge), findsNothing);
    await tester.pumpWidget(const SizedBox());
  });
}
