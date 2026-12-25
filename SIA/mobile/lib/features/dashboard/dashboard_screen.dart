import 'package:flutter/material.dart';

import '../../features/notifications/inbox.dart';
import '../auth/state/auth_controller.dart';
import '../course/presentation/course_detail_screen.dart';
import '../course/presentation/course_list_screen.dart';
import '../profile/screens/student_profile_screen.dart';
import '../review/presentation/instructor_list_screen.dart';
import '../../core/network/auth_http_client.dart';
import '../../core/network/api_client.dart';
import '../../core/theme/app_colors.dart';
import '../tasks/tasks.dart';
import 'admin_dashboard_view.dart';
import 'dashboard_models.dart';
import 'dashboard_api_service.dart';

class DashboardScreen extends StatefulWidget {
  /// برای رفتن به یک تب از منوی پایین (توسط MainLayout پر می‌شود).
  /// فقط نمای ادمین از آن استفاده می‌کند.
  final void Function(int index)? onOpenTab;

  final DashboardApiService? service;
  const DashboardScreen({Key? key, this.service, this.onOpenTab}) : super(key: key);

  @override
  State<DashboardScreen> createState() => _DashboardScreenState();
}

class _DashboardScreenState extends State<DashboardScreen> {
  // شمارهٔ تب‌ها در MainLayout (باید با ترتیب آن‌جا یکی باشد)
  static const int _coursesTab = 1;
  static const int _resourcesTab = 3;
  static const int _reportsTab = 5; // فقط برای ادمین وجود دارد

  final owner = authController.user;
  final sample = authController.isDemo;
  bool get _isAdmin => owner?.isAdmin ?? false;
  bool get active => mounted && identical(owner, authController.user);
  late final http = AuthHttpClient(null, () => active);
  late final api = widget.service ?? DashboardApiService(api: ApiClient(client: http));
  final busy = <String>{};
  final failed = <String>{};
  DashboardStatsModel? stats;
  List<Task> upcoming = [];
  List<BannerModel> _banners = [];
  List<RecentCourseModel> _recentCourses = [];

  @override
  void initState() {
    super.initState();
    if (!_isAdmin) _loadDashboardData();
  }

  @override
  void dispose() {
    if (!sample && widget.service == null && !_isAdmin) http.close();
    super.dispose();
  }

  Future<void> load<T>(String key, Future<T> Function() fetch, void Function(T) save) async {
    if (!active || busy.contains(key)) return;
    setState(() {
      busy.add(key);
      failed.remove(key);
    });
    try {
      final value = await fetch();
      if (active) save(value);
    } catch (_) {
      if (active) failed.add(key);
    } finally {
      if (active) setState(() => busy.remove(key));
    }
  }

  Future<void> _loadDashboardData() async {
    if (!active) return;
    if (sample) {
      stats = const DashboardStatsModel(currentTerm: 4, currentTermUnits: 16,
          currentTermCoursesCount: 6, passedUnits: 48, totalGpa: 17.32, terms: [
        (label: '۱۴۰۲ • پاییز', gpa: 16.6),
        (label: '۱۴۰۲ • بهار', gpa: 18.1),
      ]);
      upcoming = [Task(1, 'تحویل تمرین', DateTime.now().add(const Duration(days: 1)),
          course: 'مهندسی نرم‌افزار', lms: true)];
      setState(() {});
      return;
    }
    await Future.wait([
      load('stats', api.fetchStats, (v) => stats = v),
      load('tasks', api.fetchUpcoming, (v) => upcoming = v),
      load('banners', api.fetchBanners, (v) => _banners = v),
      load('courses', api.fetchRecentCourses, (v) => _recentCourses = v),
    ]);
  }

  @override
  Widget build(BuildContext context) {
    return Directionality(
      textDirection: TextDirection.rtl,
      child: Scaffold(
        appBar: AppBar(
          title: const Text('دستیار هوشمند دانشجویی'),
          centerTitle: true,
          elevation: 0,
          actions: [
            const InboxBell(),
            if (!sample) IconButton(
              icon: const Icon(Icons.person_outline),
              tooltip: 'پروفایل دانشجو',
              onPressed: () {
                Navigator.push(
                  context,
                  MaterialPageRoute(
                    builder: (context) => const StudentProfileScreen(),
                  ),
                );
              },
            ),
          ],
        ),
        body: _isAdmin
            ? AdminDashboardView(
                onOpenReports: () => widget.onOpenTab?.call(_reportsTab),
                onOpenResources: () => widget.onOpenTab?.call(_resourcesTab),
                onOpenCourses: () => widget.onOpenTab?.call(_coursesTab),
                onOpenInstructors: () {
                  Navigator.push(
                    context,
                    MaterialPageRoute(
                      builder: (_) => InstructorListScreen(),
                    ),
                  );
                },
              )
            : RefreshIndicator(
          onRefresh: _loadDashboardData,
          child: Align(alignment: Alignment.topCenter, child: ConstrainedBox(
          constraints: const BoxConstraints(maxWidth: 960),
          child: SingleChildScrollView(
            physics: const AlwaysScrollableScrollPhysics(),
            padding: const EdgeInsets.all(16.0),
            child: Column(
              crossAxisAlignment: CrossAxisAlignment.start,
              children: [
                Text('سلام، ${owner?.fullName.trim().isNotEmpty == true ? owner!.fullName : "دانشجو"}',
                    style: Theme.of(context).textTheme.titleLarge),
                if (sample) const Chip(label: Text('داشبورد آزمایشی • داده‌های نمونه')),
                section('stats', 'آمار تحصیلی', academic),
                section('tasks', 'تکالیف پیش‌رو', tasks),
                if (!sample) ...[
                  section('banners', '', _buildBannersSection),
                  section('courses', '', _buildRecentCoursesSection),
                ],
              ],
            ),
          ),
        )),
        ),
      ),
    );
  }

  static const missing = 'داده موجود نیست';

  Widget section(String key, String title, Widget Function() content) => Padding(
    padding: const EdgeInsets.only(top: 20),
    child: Column(crossAxisAlignment: CrossAxisAlignment.stretch, children: [
      if (title.isNotEmpty) Text(title, style: Theme.of(context).textTheme.titleMedium),
      if (busy.contains(key))
        const LinearProgressIndicator()
      else if (failed.contains(key))
        TextButton(onPressed: _loadDashboardData, child: Text(switch (key) {
          'stats' => '$missing • تلاش دوباره',
          'tasks' => 'دریافت تکالیف ممکن نشد • تلاش دوباره',
          'banners' => 'دریافت بنرها ممکن نشد • تلاش دوباره',
          _ => 'دریافت دروس ممکن نشد • تلاش دوباره',
        }))
      else
        content(),
    ]),
  );

  Widget academic() {
    final terms = stats?.terms ?? const <TermGrade>[];
    return Card(color: AppColors.surface, child: Padding(
      padding: const EdgeInsets.all(16),
      child: Column(crossAxisAlignment: CrossAxisAlignment.stretch, children: [
        Wrap(spacing: 32, runSpacing: 10, children: [
          metric('شماره ترم', stats?.currentTerm?.toString()),
          metric('واحدهای ترم', stats?.currentTermUnits?.toString()),
          metric('تعداد دروس جاری', stats?.currentTermCoursesCount?.toString()),
          metric('واحد گذرانده', stats?.passedUnits?.toString()),
          metric('معدل کل', stats?.totalGpa?.toStringAsFixed(2)),
        ]),
        const Divider(height: 28),
        const Text('معدل ترم‌ها'),
        if (terms.isEmpty) const Text(missing),
        for (final t in terms) ...[
          const SizedBox(height: 12),
          Row(children: [
            Expanded(child: Text(t.label)),
            Text(t.gpa.toStringAsFixed(2)),
          ]),
          const SizedBox(height: 4),
          LinearProgressIndicator(value: t.gpa / 20, minHeight: 8,
              color: AppColors.primaryLight, backgroundColor: AppColors.tagBg),
        ],
      ]),
    ));
  }

  Widget metric(String label, String? value) => Column(
    crossAxisAlignment: CrossAxisAlignment.start,
    children: [Text(label), Text(value ?? missing, style: const TextStyle(
        color: AppColors.primaryLight, fontSize: 18, fontWeight: FontWeight.bold))],
  );

  Widget tasks() => Column(children: [
    if (upcoming.isEmpty) const Text('تکلیف پیش‌رو ندارید.'),
    for (final t in upcoming.take(5))
      Card(color: AppColors.surface, child: ListTile(
        leading: const Icon(Icons.event_outlined),
        title: Text(t.title),
        subtitle: Text([if (t.course != null) t.course!,
          t.due!.toString().substring(0, 16)].join(' • ')),
        onTap: widget.onOpenTab == null ? null : () => widget.onOpenTab!(2),
      )),
  ]);

  Widget _buildBannersSection() {
    if (_banners.isEmpty) return const SizedBox.shrink();

    return Column(
      crossAxisAlignment: CrossAxisAlignment.start,
      children: [
        const Text(
          'اطلاعیه‌ها و بنرها',
          style: TextStyle(fontSize: 16, fontWeight: FontWeight.bold),
        ),
        const SizedBox(height: 12),
        SizedBox(
          height: 130,
          child: ListView.separated(
            scrollDirection: Axis.horizontal,
            itemCount: _banners.length,
            separatorBuilder: (_, __) => const SizedBox(width: 12),
            itemBuilder: (context, index) {
              final banner = _banners[index];
              return Container(
                width: 260,
                padding: const EdgeInsets.all(14),
                decoration: BoxDecoration(
                  gradient: LinearGradient(
                    colors: [
                      Theme.of(context).colorScheme.primary.withOpacity(0.8),
                      Theme.of(context).colorScheme.primary.withOpacity(0.4),
                    ],
                    begin: Alignment.topRight,
                    end: Alignment.bottomLeft,
                  ),
                  borderRadius: BorderRadius.circular(16),
                ),
                child: Column(
                  crossAxisAlignment: CrossAxisAlignment.start,
                  mainAxisAlignment: MainAxisAlignment.center,
                  children: [
                    Text(
                      banner.title,
                      style: const TextStyle(fontSize: 15, fontWeight: FontWeight.bold, color: AppColors.textPrimary),
                      maxLines: 1,
                      overflow: TextOverflow.ellipsis,
                    ),
                    const SizedBox(height: 6),
                    Text(
                      banner.subtitle,
                      style: const TextStyle(fontSize: 12, color: AppColors.textSecondary),
                      maxLines: 2,
                      overflow: TextOverflow.ellipsis,
                    ),
                  ],
                ),
              );
            },
          ),
        ),
      ],
    );
  }

  Widget _buildRecentCoursesSection() {
    return Column(
      crossAxisAlignment: CrossAxisAlignment.start,
      children: [
        Wrap(
          alignment: WrapAlignment.spaceBetween,
          crossAxisAlignment: WrapCrossAlignment.center,
          children: [
            const Text(
              'آخرین دروس مشاهده‌شده',
              style: TextStyle(fontSize: 16, fontWeight: FontWeight.bold),
            ),
            // ۱. با زدن این دکمه و برگشتن، داشبورد خودکار رفرش می‌شود
            TextButton.icon(
              onPressed: () async {
                await Navigator.push(
                  context,
                  MaterialPageRoute(
                    builder: (context) => const CourseListScreen(),
                  ),
                );
                _loadDashboardData();
              },
              icon: const Icon(Icons.list, size: 16),
              label: const Text('همه دروس', style: TextStyle(fontSize: 12)),
            ),
          ],
        ),
        const SizedBox(height: 10),
        if (_recentCourses.isEmpty)
          const Text('هنوز درسی مشاهده نشده است.', style: TextStyle(color: AppColors.textSecondary))
        else
          ListView.separated(
            shrinkWrap: true,
            physics: const NeverScrollableScrollPhysics(),
            itemCount: _recentCourses.length,
            separatorBuilder: (_, __) => const SizedBox(height: 10),
            itemBuilder: (context, index) {
              final course = _recentCourses[index];
              return InkWell(
                borderRadius: BorderRadius.circular(12),
                // ۲. با کلیک روی هر درس و برگشتن، داشبورد خودکار رفرش می‌شود
                onTap: () async {
                  await Navigator.push(
                    context,
                    MaterialPageRoute(
                      builder: (context) => CourseDetailScreen(
                        courseId: course.id,
                        title: course.title,
                        instructor: course.instructor,
                      ),
                    ),
                  );
                  _loadDashboardData();
                },
                child: Container(
                  padding: const EdgeInsets.all(12),
                  decoration: BoxDecoration(
                    color: Theme.of(context).colorScheme.surface,
                    borderRadius: BorderRadius.circular(12),
                    border: Border.all(color: AppColors.outline),
                  ),
                  child: Row(
                    children: [
                      CircleAvatar(
                        backgroundColor: Theme.of(context).colorScheme.primary.withOpacity(0.2),
                        child: Icon(Icons.school, color: Theme.of(context).colorScheme.primary),
                      ),
                      const SizedBox(width: 14),
                      Expanded(
                        child: Column(
                          crossAxisAlignment: CrossAxisAlignment.start,
                          children: [
                            Text(
                              course.title,
                              style: const TextStyle(fontSize: 14, fontWeight: FontWeight.bold),
                            ),
                            const SizedBox(height: 4),
                            Text(
                              'استاد: ${course.instructor}',
                              style: const TextStyle(fontSize: 12, color: AppColors.textSecondary),
                            ),
                          ],
                        ),
                      ),
                      const Icon(Icons.arrow_forward_ios, size: 14, color: AppColors.textSecondary),
                    ],
                  ),
                ),
              );
            },
          ),
      ],
    );
  }
}
