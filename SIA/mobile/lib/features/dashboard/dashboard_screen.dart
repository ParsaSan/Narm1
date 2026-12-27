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

  static const _canvas = Color(0xFF070B19);
  static const _panel = Color(0xFF0B152A);
  static const _edge = Color(0xFF202C40);
  static const _blue = Color(0xFF2250BC);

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
    if (!_isAdmin && !sample) {
      DashboardApiService.visits.addListener(_refreshCourses);
    }
    if (!_isAdmin) _loadDashboardData();
  }

  @override
  void dispose() {
    if (!sample && widget.service == null && !_isAdmin) http.close();
    DashboardApiService.visits.removeListener(_refreshCourses);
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

  bool _coursesPending = false;

  // A visit can finish after a quick pop or during an earlier GET.
  Future<void> _refreshCourses() async {
    if (busy.contains('courses')) {
      _coursesPending = true;
      return;
    }
    do {
      _coursesPending = false;
      await load('courses', api.fetchRecentCourses, (v) => _recentCourses = v);
    } while (active && _coursesPending);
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
      _refreshCourses(),
    ]);
  }

  @override
  Widget build(BuildContext context) {
    return Directionality(
      textDirection: TextDirection.rtl,
      child: Scaffold(
        backgroundColor: _canvas,
        appBar: AppBar(
          backgroundColor: _panel,
          surfaceTintColor: Colors.transparent,
          foregroundColor: AppColors.textPrimary,
          titleTextStyle: Theme.of(context).textTheme.titleMedium?.copyWith(
              color: AppColors.textPrimary, fontWeight: FontWeight.bold, fontSize: 16),
          leading: const InboxBell(),
          title: const Text('دستیار هوشمند دانشجویی'),
          centerTitle: true,
          elevation: 0,
          actions: [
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
                  _buildWelcomeHeader(),
                  if (sample) const Chip(label: Text('داشبورد آزمایشی • داده‌های نمونه')),
                  section('stats', '', _buildStatsSection),
                  if (!sample) ...[
                    if (_banners.isNotEmpty || busy.contains('banners') || failed.contains('banners'))
                      section('banners', '', _buildBannersSection),
                    _buildRecentCoursesSection(),
                  ],
                  if (stats?.totalGpa != null && !failed.contains('stats'))
                    Padding(
                      padding: const EdgeInsets.only(top: 18),
                      child: Row(children: [
                        const Text('معدل کل'),
                        const SizedBox(width: 8),
                        Text(stats!.totalGpa!.toStringAsFixed(2),
                            style: const TextStyle(color: AppColors.accent,
                                fontWeight: FontWeight.bold)),
                      ]),
                    ),
                  section('tasks', 'تکالیف پیش‌رو', tasks),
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
    padding: EdgeInsets.only(top: key == 'courses' ? 10 : key == 'banners' ? 26 : 20),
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

  Widget _buildWelcomeHeader() {
    return Container(
      width: double.infinity,
      padding: const EdgeInsets.all(16),
      decoration: BoxDecoration(
        color: _panel,
        borderRadius: BorderRadius.circular(16),
        border: Border.all(color: _edge),
      ),
      child: Column(
        crossAxisAlignment: CrossAxisAlignment.start,
        children: [
          Text(
            'سلام، ${owner?.fullName.trim().isNotEmpty == true ? owner!.fullName : "دانشجو"} عزیز! 👋',
            style: TextStyle(fontSize: 18, fontWeight: FontWeight.bold),
          ),
          SizedBox(height: 6),
          Text(
            'به سامانه یکپارچه دروس و منابع خوش آمدید.',
            style: TextStyle(fontSize: 13, color: Colors.grey),
          ),
        ],
      ),
    );
  }

  Widget _buildStatsSection() {
    final terms = stats!.terms;
    final change = terms.length < 2
        ? null
        : terms.last.gpa.compareTo(terms[terms.length - 2].gpa);
    final trend = switch (change) {
      null => null,
      0 => 'ثابت',
      > 0 => 'صعودی',
      _ => 'نزولی',
    };
    return Row(
      children: [
        Expanded(
          child: _buildAdvancedStatCard(
            title: stats?.currentTerm?.toString(),
            prefix: 'ترم',
            subtitle: stats?.passedUnits?.toString(),
            suffix: 'واحد گذرانده',
            icon: Icons.calendar_today,
            tag: 'ترم جاری',
          ),
        ),
        const SizedBox(width: 8),
        Expanded(
          child: _buildAdvancedStatCard(
            title: stats?.currentTermUnits?.toString(),
            unit: 'واحد',
            subtitle: stats?.currentTermCoursesCount?.toString(),
            suffix: 'درس انتخابی',
            icon: Icons.assignment_outlined,
            tag: 'واحدهای ترم',
          ),
        ),
        const SizedBox(width: 8),
        Expanded(
          child: InkWell(
            onTap: _showGpaChartDialog,
            borderRadius: BorderRadius.circular(12),
            child: _buildAdvancedStatCard(
              title: trend ?? (terms.isEmpty ? null : 'نامشخص'),
              subtitle: terms.isEmpty ? null : 'مشاهده نمودار معدل',
              icon: change == -1 ? Icons.trending_down : change == 0 ? Icons.trending_flat : Icons.trending_up,
              tag: 'عملکرد تحصیلی',
              isClickable: true,
            ),
          ),
        ),
      ],
    );
  }

  Widget _buildAdvancedStatCard({
    required String? title,
    required String? subtitle,
    String? prefix,
    String? unit,
    String? suffix,
    required IconData icon,
    required String tag,
    bool isClickable = false,
  }) {
    return Container(
      padding: const EdgeInsets.symmetric(vertical: 12, horizontal: 8),
      decoration: BoxDecoration(
        color: _panel,
        borderRadius: BorderRadius.circular(12),
        border: Border.all(
          color: isClickable ? Colors.blue.withValues(alpha: 0.5) : _edge,
        ),
      ),
      child: Column(
        children: [
          Row(
            mainAxisAlignment: MainAxisAlignment.center,
            children: [
              Icon(icon, color: _blue, size: 18),
              const SizedBox(width: 4),
              Flexible(
                  child: FittedBox(
                      fit: BoxFit.scaleDown,
                      child: Text(
                        tag,
                        style: const TextStyle(fontSize: 11, color: Colors.grey),
                        maxLines: 1,
                      ))),
            ],
          ),
          const SizedBox(height: 6),
          FittedBox(
              fit: BoxFit.scaleDown,
              child: DefaultTextStyle.merge(
                style: const TextStyle(fontSize: 15, fontWeight: FontWeight.bold),
                child: Row(mainAxisSize: MainAxisSize.min, children: [
                  if (prefix != null) Text('$prefix '),
                  Text(title ?? missing),
                  if (unit != null) Text(' $unit'),
                ]),
              )),
          const SizedBox(height: 4),
          if (isClickable && subtitle != null)
            Text('$subtitle\n📊', textAlign: TextAlign.center,
                style: const TextStyle(fontSize: 10, height: 1.4,
                    color: Colors.lightBlueAccent, fontWeight: FontWeight.bold))
          else
            FittedBox(
                fit: BoxFit.scaleDown,
                child: DefaultTextStyle.merge(
                  style: TextStyle(
                    fontSize: 10,
                    color: isClickable
                        ? Colors.lightBlueAccent
                        : Theme.of(context).colorScheme.onSurfaceVariant,
                    fontWeight: isClickable ? FontWeight.bold : FontWeight.normal,
                  ),
                  child: Row(mainAxisSize: MainAxisSize.min, children: [
                    Text(subtitle ?? missing),
                    if (suffix != null) Text(' $suffix'),
                  ]),
                )),
        ],
      ),
    );
  }

  void _showGpaChartDialog() {
    final terms = stats!.terms;

    showDialog(
      context: context,
      builder: (context) {
        return Directionality(
          textDirection: TextDirection.rtl,
          child: AlertDialog(
            insetPadding: const EdgeInsets.symmetric(horizontal: 38, vertical: 20),
            surfaceTintColor: Colors.transparent,
            backgroundColor: _panel,
            shape: RoundedRectangleBorder(borderRadius: BorderRadius.circular(16)),
            title: const Row(
              children: [
                Icon(Icons.insights, color: Colors.blueAccent),
                SizedBox(width: 8),
                Expanded(child: Text('نمودار روند معدل ترم‌ها', style: TextStyle(fontSize: 16))),
              ],
            ),
            scrollable: true,
            actionsPadding: const EdgeInsets.fromLTRB(24, 8, 24, 24),
            content: terms.isEmpty
                ? const Text(missing)
                : SizedBox(
              width: 268,
              child: Column(
                children: [
                  const Text(
                    'روند پیشرفت معدل در ترم‌های گذشته:',
                    style: TextStyle(fontSize: 12, color: Colors.grey),
                  ),
                  const SizedBox(height: 32),
                  SingleChildScrollView(
                    scrollDirection: Axis.horizontal,
                    child: Row(
                      mainAxisAlignment: MainAxisAlignment.spaceEvenly,
                      crossAxisAlignment: CrossAxisAlignment.end,
                      children: List.generate(terms.length, (index) {
                        final term = terms[index];
                        final gpa = term.gpa;
                        final barHeight = (gpa / 20.0) * 110.0;
                        return SizedBox(
                            width: 48,
                            child: Column(
                              mainAxisAlignment: MainAxisAlignment.end,
                              children: [
                                Text(
                                  gpa.toStringAsFixed(2).replaceFirst(RegExp(r'0$'), ''),
                                  style: const TextStyle(
                                      fontSize: 10, fontWeight: FontWeight.bold),
                                ),
                                const SizedBox(height: 4),
                                Container(
                                  width: 24,
                                  height: barHeight,
                                  decoration: BoxDecoration(
                                    gradient: const LinearGradient(
                                      colors: [Color(0xFF3168BC), Color(0xFF10B9B7)],
                                      begin: Alignment.bottomCenter,
                                      end: Alignment.topCenter,
                                    ),
                                    borderRadius: BorderRadius.circular(6),
                                  ),
                                ),
                                const SizedBox(height: 6),
                                Text(
                                  term.label.startsWith('ردیف ')
                                      ? term.label.replaceFirst('ردیف ', 'ترم ')
                                      : term.label,
                                  textAlign: TextAlign.center,
                                  maxLines: 2,
                                  overflow: TextOverflow.ellipsis,
                                  style: const TextStyle(fontSize: 10, color: Colors.grey),
                                ),
                              ],
                            ));
                      }),
                    ),
                  ),
                ],
              ),
            ),
            actions: [
              TextButton(
                onPressed: () => Navigator.pop(context),
                child: const Text('بستن'),
              ),
            ],
          ),
        );
      },
    );
  }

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
          height: 132,
          child: ListView.separated(
            scrollDirection: Axis.horizontal,
            itemCount: _banners.length,
            separatorBuilder: (_, __) => const SizedBox(width: 12),
            itemBuilder: (context, index) {
              final banner = _banners[index];
              return Container(
                width: 264,
                padding: const EdgeInsets.all(14),
                decoration: BoxDecoration(
                  gradient: const LinearGradient(
                    colors: [
                      Color(0xFF14327C),
                      Color(0xFF0E1E4F),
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
      crossAxisAlignment: CrossAxisAlignment.stretch,
      children: [
        const SizedBox(height: 20),
        _courseHeader(),
        section('courses', '', _courseList),
      ],
    );
  }

  Widget _courseHeader() => Wrap(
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
          await _refreshCourses();
        },
        icon: const Icon(Icons.list, size: 16),
        label: const Text('همه دروس', style: TextStyle(fontSize: 12)),
      ),
    ],
  );

  Widget _courseList() {
    if (_recentCourses.isEmpty) {
      return const Text('هنوز درسی مشاهده نشده است.', style: TextStyle(color: AppColors.textSecondary));
    }
    return ListView.separated(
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
                  dashboard: api,
                  courseId: course.id,
                  title: course.title,
                  instructor: course.instructor,
                ),
              ),
            );
            await _refreshCourses();
          },
          child: Container(
            padding: const EdgeInsets.all(12),
            decoration: BoxDecoration(
              color: _panel,
              borderRadius: BorderRadius.circular(12),
              border: Border.all(color: _edge),
            ),
            child: Row(
              children: [
                CircleAvatar(
                  backgroundColor: _blue.withOpacity(0.2),
                  child: Icon(Icons.school, color: _blue),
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
    );
  }
}
