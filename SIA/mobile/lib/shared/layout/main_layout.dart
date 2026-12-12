import 'package:flutter/material.dart';

import '../../features/auth/state/auth_controller.dart';
import '../../features/course/presentation/course_list_screen.dart';
import '../../features/dashboard/dashboard_screen.dart';
import '../../features/profile/screens/student_profile_screen.dart';
import '../../features/report/presentation/admin_reports_screen.dart';
import '../../features/resource/presentation/resource_bank_screen.dart';
import 'placeholder_page.dart';

class _Tab {
  const _Tab(this.label, this.icon, this.selectedIcon, this.page);
  final String label;
  final IconData icon;
  final IconData selectedIcon;
  final Widget page;
}

/// صفحه‌ی اصلی بعد از ورود: منوی پایین.
/// برای ADMIN تب «مدیریت گزارش‌ها» هم نمایش داده می‌شود.
class MainLayout extends StatefulWidget {
  const MainLayout({super.key});

  @override
  State<MainLayout> createState() => _MainLayoutState();
}

class _MainLayoutState extends State<MainLayout> {
  int _index = 0;
  int _dashboardRefreshKey = 0;

  final Set<int> _opened = {0};

  static const _baseTabs = <_Tab>[
    _Tab('داشبورد', Icons.home_outlined, Icons.home_rounded, DashboardScreen()),
    _Tab('دروس', Icons.menu_book_outlined, Icons.menu_book_rounded,
        CourseListScreen()),
    _Tab('تکالیف', Icons.assignment_outlined, Icons.assignment_rounded,
        PlaceholderPage(title: 'تکالیف', icon: Icons.assignment_rounded)),
    _Tab('منابع', Icons.library_books_outlined, Icons.library_books_rounded,
        ResourceBankScreen()),
    _Tab('پروفایل', Icons.person_outline_rounded, Icons.person_rounded,
        StudentProfileScreen()),
  ];

  static const _adminReportsTab = _Tab(
    'گزارش‌ها',
    Icons.flag_outlined,
    Icons.flag_rounded,
    AdminReportsScreen(),
  );

  /// رفتن به یک تب از بیرون منو (مثلاً از میان‌بُرهای داشبورد ادمین)
  void _openTab(int i) {
    setState(() {
      _index = i;
      _opened.add(i);
    });
  }

  @override
  Widget build(BuildContext context) {
    return ListenableBuilder(
      listenable: authController,
      builder: (context, _) {
        final isAdmin =
            (authController.user?.role ?? '').toUpperCase() == 'ADMIN';
        final tabs = isAdmin ? [..._baseTabs, _adminReportsTab] : _baseTabs;
        final safeIndex = _index >= tabs.length ? 0 : _index;

        return Scaffold(
          body: IndexedStack(
            index: safeIndex,
            children: [
              for (var i = 0; i < tabs.length; i++)
                if (!_opened.contains(i))
                  const SizedBox.shrink()
                else if (i == 0)
                  DashboardScreen(
                    key: ValueKey(_dashboardRefreshKey),
                    onOpenTab: _openTab,
                  )
                else
                  tabs[i].page,
            ],
          ),
          bottomNavigationBar: NavigationBar(
            selectedIndex: safeIndex,
            onDestinationSelected: (i) => setState(() {
              if (i == 0 && safeIndex != 0) {
                _dashboardRefreshKey++;
              }
              _index = i;
              _opened.add(i);
            }),
            destinations: [
              for (final t in tabs)
                NavigationDestination(
                  icon: Icon(t.icon),
                  selectedIcon: Icon(t.selectedIcon),
                  label: t.label,
                ),
            ],
          ),
        );
      },
    );
  }
}