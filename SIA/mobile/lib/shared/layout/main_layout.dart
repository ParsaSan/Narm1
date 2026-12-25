import 'package:flutter/material.dart';

import '../../core/theme/app_colors.dart';
import '../../features/auth/state/auth_controller.dart';
import '../../features/course/presentation/course_list_screen.dart';
import '../../features/dashboard/dashboard_screen.dart';
import '../../features/profile/screens/student_profile_screen.dart';
import '../../features/report/presentation/admin_reports_screen.dart';
import '../../features/resource/presentation/resource_bank_screen.dart';
import '../../features/tasks/tasks_screen.dart';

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
  const MainLayout({super.key, this.preview = false});
  final bool preview;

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
        TasksScreen()),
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
      if (i == 0 && _index != 0) _dashboardRefreshKey++;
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

        return LayoutBuilder(builder: (context, bounds) {
          final wide = bounds.maxWidth >= 840;
          final compact = bounds.maxWidth < tabs.length * 72;
          return Scaffold(
            backgroundColor: AppColors.background,
            body: Row(
              textDirection: TextDirection.rtl,
              children: [
                // Keep the stack in the same slot when crossing the breakpoint.
                if (wide)
                  ColoredBox(
                    color: AppColors.surface,
                    child: LayoutBuilder(builder: (context, size) {
                      final minimum = tabs.length * 88.0 + 24;
                      return SingleChildScrollView(
                        primary: false,
                        child: SizedBox(
                          height: size.maxHeight < minimum ? minimum : size.maxHeight,
                          child: NavigationRail(
                            backgroundColor: AppColors.surface,
                            indicatorColor: AppColors.navIndicator,
                            selectedIconTheme: const IconThemeData(color: AppColors.textPrimary),
                            selectedLabelTextStyle: const TextStyle(color: AppColors.accent),
                            unselectedLabelTextStyle: const TextStyle(color: AppColors.textSecondary),
                            labelType: NavigationRailLabelType.all,
                            selectedIndex: safeIndex,
                            onDestinationSelected: _openTab,
                            destinations: [
                              for (final t in tabs)
                                NavigationRailDestination(
                                  icon: Icon(t.icon),
                                  selectedIcon: Icon(t.selectedIcon),
                                  label: Text(t.label),
                                ),
                            ],
                          ),
                        ),
                      );
                    }),
                  )
                else
                  const SizedBox.shrink(),
                Expanded(
                  child: IndexedStack(
                    index: safeIndex,
                    sizing: StackFit.expand,
                    children: [
                      for (var i = 0; i < tabs.length; i++)
                        if (!_opened.contains(i))
                          const SizedBox.shrink()
                        else if (i == 0)
                          DashboardScreen(
                            key: ValueKey(_dashboardRefreshKey),
                            onOpenTab: _openTab,
                          )
                        else if (widget.preview && (i == 3 || i == 4))
                          Scaffold(
                            appBar: AppBar(title: Text('${tabs[i].label} • نمونه')),
                            body: const Center(child: Padding(
                              padding: EdgeInsets.all(24),
                              child: Text('در نمایش آفلاین داده‌ای برای این بخش نداریم.',
                                  textAlign: TextAlign.center),
                            )),
                          )
                        else
                          tabs[i].page,
                    ],
                  ),
                ),
              ],
            ),
            bottomNavigationBar: wide ? null : NavigationBar(
              selectedIndex: safeIndex,
              onDestinationSelected: _openTab,
              labelBehavior: compact
                  ? NavigationDestinationLabelBehavior.onlyShowSelected
                  : NavigationDestinationLabelBehavior.alwaysShow,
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
        });
      },
    );
  }
}
