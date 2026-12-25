import 'package:flutter/material.dart';
import 'package:flutter_localizations/flutter_localizations.dart';
import 'package:flutter_test/flutter_test.dart';
import 'package:mobile/core/theme/app_colors.dart';
import 'package:mobile/core/theme/app_theme.dart';
import 'package:mobile/features/auth/state/auth_controller.dart';
import 'package:mobile/features/notifications/inbox.dart';
import 'package:mobile/features/sync/sync_home.dart';
import 'package:mobile/shared/layout/main_layout.dart';
import 'package:shared_preferences/shared_preferences.dart';

void main() {
  Future<void> preview(WidgetTester tester, double width) async {
    tester.view.devicePixelRatio = 1;
    tester.view.physicalSize = Size(width, 800);
    addTearDown(tester.view.resetPhysicalSize);
    addTearDown(tester.view.resetDevicePixelRatio);
    authController.loginAsDemo();
    await tester.pumpWidget(MaterialApp(
      theme: AppTheme.dark,
      locale: const Locale('fa'),
      supportedLocales: const [Locale('fa')],
      localizationsDelegates: GlobalMaterialLocalizations.delegates,
      builder: inboxBuilder,
      home: const MainLayout(preview: true),
    ));
    await tester.pumpAndSettle();
  }

  testWidgets('phone keeps bottom navigation and offline tabs', (tester) async {
    await preview(tester, 390);
    expect(find.byType(NavigationBar), findsOneWidget);
    expect(find.byType(NavigationRail), findsNothing);
    expect(find.byType(InboxBell), findsOneWidget);
    for (final label in ['تکالیف', 'منابع', 'پروفایل', 'داشبورد']) {
      await tester.tap(find.text(label));
      await tester.pumpAndSettle();
      if (label == 'منابع' || label == 'پروفایل') {
        expect(find.textContaining('نمایش آفلاین'), findsOneWidget);
      }
      expect(tester.takeException(), isNull);
    }
    expect(find.byType(InboxBell), findsOneWidget);
    await tester.pumpWidget(const SizedBox());
  });

  testWidgets('RTL rail and course search survive resizing', (tester) async {
    await preview(tester, 1200);
    final rail = find.byType(NavigationRail);
    expect(tester.getRect(rail).right, 1200);
    expect(find.byType(NavigationBar), findsNothing);
    await tester.tap(find.text('دروس'));
    await tester.pumpAndSettle();
    await tester.enterText(find.byType(TextField), 'xyz');
    await tester.pumpAndSettle();
    tester.view.physicalSize = const Size(360, 800);
    await tester.pumpAndSettle();
    expect(tester.widget<NavigationBar>(find.byType(NavigationBar)).selectedIndex, 1);
    expect(find.text('xyz'), findsOneWidget);
    expect(tester.takeException(), isNull);
    tester.view.physicalSize = const Size(840, 800);
    await tester.pumpAndSettle();
    expect(tester.widget<NavigationRail>(rail).selectedIndex, 1);
    expect(find.text('xyz'), findsOneWidget);
    expect(tester.takeException(), isNull);
    await tester.pumpWidget(const SizedBox());
  });

  testWidgets('restored sync banner fills the viewport', (tester) async {
    SharedPreferences.setMockInitialValues({
      'auth_token': 'test', 'auth_user_id': 7, 'auth_role': 'STUDENT',
    });
    await authController.restoreSession();
    await tester.binding.setSurfaceSize(const Size(1280, 760));
    addTearDown(() => tester.binding.setSurfaceSize(null));
    await tester.pumpWidget(MaterialApp(theme: AppTheme.dark, home: SyncHome(
      freshLogin: false,
      fetch: () async => {'lmsStatus': 'IN_PROGRESS', 'erpStatus': 'FAILED'},
      child: const Text('dashboard'),
    )));
    await tester.pump();
    await tester.pump(const Duration(milliseconds: 100));
    final panel = find.byKey(const ValueKey('sync-panel'));
    expect(tester.getSize(panel).width, 1280);
    expect(tester.widget<Material>(panel).color, AppColors.surface);
    expect(find.text('dashboard'), findsOneWidget);
    await tester.tap(find.text('بستن'));
    await tester.pumpAndSettle();
    expect(panel, findsNothing);
    await tester.pumpWidget(const SizedBox());
  });
}
