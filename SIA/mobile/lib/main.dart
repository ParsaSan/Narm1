import 'package:flutter/material.dart';

import 'features/notifications/inbox.dart';
import 'package:flutter_localizations/flutter_localizations.dart';

import 'core/app_routes.dart';
import 'core/network/auth_http_client.dart';
import 'core/theme/app_theme.dart';
import 'features/auth/presentation/login_screen.dart';
import 'features/auth/presentation/welcome_screen.dart';
import 'features/auth/state/auth_controller.dart';
import 'features/sync/sync_home.dart';
import 'features/course/presentation/course_list_screen.dart';
import 'features/dashboard/dashboard_screen.dart';
import 'features/tasks/tasks_screen.dart';
import 'shared/layout/main_layout.dart';

final navigatorKey = GlobalKey<NavigatorState>();
Future<void> main() async {
  WidgetsFlutterBinding.ensureInitialized();
  if (const bool.fromEnvironment('SIA_TASKS_MOCK')) {
    // Avoid real login (which triggers LMS and ERP) during offline previews.
    authController.loginAsDemo();
    runApp(MaterialApp(
      theme: AppTheme.dark,
      locale: Locale('fa'),
      supportedLocales: [Locale('fa')],
      localizationsDelegates: GlobalMaterialLocalizations.delegates,
      home: const TasksScreen(),
    ));
    return;
  }
  if (const bool.fromEnvironment('SIA_NOTIFICATIONS_MOCK')) {
    authController.loginAsDemo();
    runApp(MaterialApp(
      theme: AppTheme.dark,
      locale: const Locale('fa'),
      supportedLocales: const [Locale('fa')],
      localizationsDelegates: GlobalMaterialLocalizations.delegates,
      builder: inboxBuilder,
      home: const InboxPreview(),
    ));
    return;
  }
  if (const bool.fromEnvironment('SIA_DASHBOARD_MOCK')) {
    authController.loginAsDemo();
    runApp(MaterialApp(
      theme: AppTheme.dark,
      locale: const Locale('fa'),
      supportedLocales: const [Locale('fa')],
      localizationsDelegates: GlobalMaterialLocalizations.delegates,
      builder: inboxBuilder,
      home: const DashboardScreen(),
    ));
    return;
  }
  if (const bool.fromEnvironment('SIA_COURSES_MOCK')) {
    authController.loginAsDemo();
    runApp(MaterialApp(
      theme: AppTheme.dark,
      locale: const Locale('fa'),
      supportedLocales: const [Locale('fa')],
      localizationsDelegates: GlobalMaterialLocalizations.delegates,
      home: const CourseListScreen(),
    ));
    return;
  }
  if (const bool.fromEnvironment('SIA_LAYOUT_MOCK')) {
    authController.loginAsDemo();
    runApp(MaterialApp(
      debugShowCheckedModeBanner: false,
      theme: AppTheme.dark,
      locale: const Locale('fa'),
      supportedLocales: const [Locale('fa')],
      localizationsDelegates: GlobalMaterialLocalizations.delegates,
      builder: inboxBuilder,
      home: const MainLayout(preview: true),
    ));
    return;
  }
  await authController.restoreSession();

  // اگر سرور 401 داد: خروج و برگشت به صفحه‌ی خوش‌آمد
  AuthHttpClient.onUnauthorized = () {
    authController.logout();
    navigatorKey.currentState
        ?.pushNamedAndRemoveUntil(AppRoutes.welcome, (_) => false);
  };

  runApp(const SiamApp());
}

class SiamApp extends StatelessWidget {
  const SiamApp({super.key});

  @override
  Widget build(BuildContext context) {
    return MaterialApp(
      builder: inboxBuilder,
      title: 'سامانه دانشگاهی SIA',
      debugShowCheckedModeBanner: false,
      theme: AppTheme.dark,
      locale: const Locale('fa', 'IR'),
      supportedLocales: const [Locale('fa', 'IR'), Locale('en', 'US')],
      localizationsDelegates: const [
        GlobalMaterialLocalizations.delegate,
        GlobalWidgetsLocalizations.delegate,
        GlobalCupertinoLocalizations.delegate,
      ],
      initialRoute:
          authController.isLoggedIn ? AppRoutes.home : AppRoutes.welcome,
      routes: {
        AppRoutes.welcome: (_) => const WelcomeScreen(),
        AppRoutes.login: (_) => const LoginScreen(),
        AppRoutes.home: (context) => SyncHome(
          freshLogin: ModalRoute.of(context)?.settings.arguments == SyncEntry.login,
          child: const MainLayout(),
        ),
      },
    );
  }
}