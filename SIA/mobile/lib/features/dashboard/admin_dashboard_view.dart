import 'package:flutter/material.dart';

/// داشبورد مدیر سیستم (فقط ADMIN).
///
/// این ویجت عمداً هیچ import پروژه‌ای ندارد و فقط محتوای صفحه را می‌سازد
/// (بدون Scaffold و AppBar)، تا بتوان آن را داخل صفحهٔ داشبورد فعلی
/// جایگزین محتوای دانشجویی کرد. مقصد هر میان‌بر با callback مشخص می‌شود.
/// آمار جعلی نمایش داده نمی‌شود؛ وقتی بک endpoint آمار داد، یک کارت
/// آمار بالای میان‌بُرها اضافه می‌شود.
class AdminDashboardView extends StatelessWidget {
  final VoidCallback? onOpenReports;
  final VoidCallback? onOpenResources;
  final VoidCallback? onOpenCourses;
  final VoidCallback? onOpenInstructors;

  const AdminDashboardView({
    super.key,
    this.onOpenReports,
    this.onOpenResources,
    this.onOpenCourses,
    this.onOpenInstructors,
  });

  static const Color _bg = Color(0xFF070D1E);
  static const Color _card = Color(0xFF0E1B38);
  static const Color _blue = Color(0xFF1D4ED8);
  static const Color _lightBlue = Color(0xFF6EA8FE);

  @override
  Widget build(BuildContext context) {
    return Directionality(
      textDirection: TextDirection.rtl,
      child: Container(
        color: _bg,
        child: ListView(
          padding: const EdgeInsets.all(16),
          children: [
            _buildHeader(),
            const SizedBox(height: 24),
            const Text(
              'مدیریت سامانه',
              style: TextStyle(
                fontSize: 15,
                fontWeight: FontWeight.bold,
                color: Colors.white,
              ),
            ),
            const SizedBox(height: 12),
            GridView.count(
              crossAxisCount: 2,
              shrinkWrap: true,
              physics: const NeverScrollableScrollPhysics(),
              mainAxisSpacing: 12,
              crossAxisSpacing: 12,
              childAspectRatio: 1.15,
              children: [
                _ShortcutCard(
                  icon: Icons.flag_outlined,
                  title: 'گزارش‌ها',
                  subtitle: 'بررسی و مدیریت گزارش‌های محتوا',
                  onTap: onOpenReports,
                ),
                _ShortcutCard(
                  icon: Icons.library_books_outlined,
                  title: 'بانک جزوه',
                  subtitle: 'مشاهده و حذف جزوه‌ها',
                  onTap: onOpenResources,
                ),
                _ShortcutCard(
                  icon: Icons.menu_book_outlined,
                  title: 'دروس',
                  subtitle: 'فهرست دروس و تالار گفتگو',
                  onTap: onOpenCourses,
                ),
                _ShortcutCard(
                  icon: Icons.groups_outlined,
                  title: 'ارزیابی اساتید',
                  subtitle: 'نظرهای ثبت‌شده دربارهٔ اساتید',
                  onTap: onOpenInstructors,
                ),
              ],
            ),
            const SizedBox(height: 24),
            _buildPowersCard(),
            const SizedBox(height: 40),
          ],
        ),
      ),
    );
  }

  Widget _buildHeader() {
    return Container(
      padding: const EdgeInsets.all(16),
      decoration: BoxDecoration(
        color: _card,
        borderRadius: BorderRadius.circular(20),
        border: Border.all(color: Colors.white.withOpacity(0.06)),
      ),
      child: Row(
        children: [
          const CircleAvatar(
            radius: 28,
            backgroundColor: _lightBlue,
            child: Icon(
              Icons.admin_panel_settings_rounded,
              size: 30,
              color: Colors.black87,
            ),
          ),
          const SizedBox(width: 14),
          Expanded(
            child: Column(
              crossAxisAlignment: CrossAxisAlignment.start,
              children: [
                const Text(
                  'سلام، مدیر سیستم',
                  style: TextStyle(
                    fontSize: 17,
                    fontWeight: FontWeight.bold,
                    color: Colors.white,
                  ),
                ),
                const SizedBox(height: 4),
                Container(
                  padding:
                      const EdgeInsets.symmetric(horizontal: 8, vertical: 3),
                  decoration: BoxDecoration(
                    color: _blue.withOpacity(0.25),
                    borderRadius: BorderRadius.circular(6),
                  ),
                  child: const Text(
                    'دسترسی مدیریتی فعال',
                    style: TextStyle(fontSize: 11, color: _lightBlue),
                  ),
                ),
              ],
            ),
          ),
        ],
      ),
    );
  }

  Widget _buildPowersCard() {
    const items = [
      'حذف هر جزوه و هر پست تالار',
      'رسیدگی به گزارش‌های محتوا',
      'دیدن نام واقعی نویسندهٔ نظرهای ناشناس',
      'دسترسی به همهٔ دروس بدون نیاز به ثبت‌نام',
    ];
    return Container(
      padding: const EdgeInsets.all(16),
      decoration: BoxDecoration(
        color: _card,
        borderRadius: BorderRadius.circular(16),
        border: Border.all(color: Colors.white.withOpacity(0.06)),
      ),
      child: Column(
        crossAxisAlignment: CrossAxisAlignment.start,
        children: [
          const Text(
            'اختیارات شما',
            style: TextStyle(
              fontSize: 13,
              fontWeight: FontWeight.bold,
              color: Colors.white70,
            ),
          ),
          const SizedBox(height: 10),
          ...items.map(
            (t) => Padding(
              padding: const EdgeInsets.only(bottom: 8),
              child: Row(
                children: [
                  Icon(Icons.check_circle_outline,
                      size: 16, color: Colors.blue.shade400),
                  const SizedBox(width: 8),
                  Expanded(
                    child: Text(
                      t,
                      style:
                          const TextStyle(fontSize: 12, color: Colors.white),
                    ),
                  ),
                ],
              ),
            ),
          ),
        ],
      ),
    );
  }
}

class _ShortcutCard extends StatelessWidget {
  final IconData icon;
  final String title;
  final String subtitle;
  final VoidCallback? onTap;

  const _ShortcutCard({
    required this.icon,
    required this.title,
    required this.subtitle,
    this.onTap,
  });

  @override
  Widget build(BuildContext context) {
    return Material(
      color: AdminDashboardView._card,
      borderRadius: BorderRadius.circular(16),
      child: InkWell(
        borderRadius: BorderRadius.circular(16),
        onTap: onTap,
        child: Container(
          padding: const EdgeInsets.all(14),
          decoration: BoxDecoration(
            borderRadius: BorderRadius.circular(16),
            border: Border.all(color: Colors.white.withOpacity(0.06)),
          ),
          child: Column(
            crossAxisAlignment: CrossAxisAlignment.start,
            mainAxisAlignment: MainAxisAlignment.spaceBetween,
            children: [
              Container(
                padding: const EdgeInsets.all(8),
                decoration: BoxDecoration(
                  color: AdminDashboardView._blue.withOpacity(0.25),
                  borderRadius: BorderRadius.circular(10),
                ),
                child: Icon(icon, size: 22, color: AdminDashboardView._lightBlue),
              ),
              Column(
                crossAxisAlignment: CrossAxisAlignment.start,
                children: [
                  Text(
                    title,
                    style: const TextStyle(
                      fontSize: 14,
                      fontWeight: FontWeight.bold,
                      color: Colors.white,
                    ),
                  ),
                  const SizedBox(height: 4),
                  Text(
                    subtitle,
                    maxLines: 2,
                    overflow: TextOverflow.ellipsis,
                    style: const TextStyle(
                      fontSize: 11,
                      color: Colors.white60,
                      height: 1.4,
                    ),
                  ),
                ],
              ),
            ],
          ),
        ),
      ),
    );
  }
}