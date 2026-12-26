import 'package:flutter/material.dart';
import '../data/course_model.dart';
import '../data/course_api_service.dart';
import 'widgets/course_card.dart';
import 'erp_button.dart';
import '../../auth/state/auth_controller.dart';
import 'course_detail_screen.dart';
import '../../dashboard/dashboard_api_service.dart';
import '../../review/presentation/instructor_list_screen.dart';

class CourseListScreen extends StatefulWidget {
  const CourseListScreen({super.key});

  @override
  State<CourseListScreen> createState() => _CourseListScreenState();
}

class _CourseListScreenState extends State<CourseListScreen> {
  static const _filters = ['همه', 'تخصصی', 'پایه', 'عمومی'];

  final sample = authController.isDemo;
  int request = 0;
  String _selectedFilter = 'همه';
  String _query = '';

  List<Course> _allCourses = [];
  bool _isLoading = true;
  String? _errorMessage;

  @override
  void initState() {
    super.initState();
    _fetchCoursesFromServer();
  }

  Future<void> _fetchCoursesFromServer() async {
    final generation = ++request;
    setState(() {
      _isLoading = true;
      _errorMessage = null;
    });

    try {
      final courses = sample ? [
        for (final s in AccessStatus.values)
          Course.fromJson({
            'id': s.index + 1, 'title': 'درس آزمایشی ${s.index + 1}',
            'academicStatus': s.name.toUpperCase(), 'units': 3,
            'instructorName': 'استاد نمونه', 'groupNo': '۰۱',
            'deliveryMode': s == AccessStatus.current ? 'مجازی' : 'حضوری',
            if (s == AccessStatus.failed) 'scheduleText': 'شنبه ۱۰ تا ۱۲',
          }),
      ] : await CourseApiService.fetchCourses();
      if (!mounted || generation != request) return;
      setState(() {
        _allCourses = courses;
        _isLoading = false;
      });
    } catch (e) {
      if (!mounted || generation != request) return;
      setState(() {
        _errorMessage = 'خطا در برقراری ارتباط با سرور. آیا بک‌اند روشن است؟';
        _isLoading = false;
      });
    }
  }

  String _norm(String s) => s
      .replaceAll('ي', 'ی')
      .replaceAll('ك', 'ک')
      .toLowerCase()
      .trim();

  List<Course> get _filtered {
    final q = _norm(_query);
    return _allCourses.where((c) {
      final okType = _selectedFilter == 'همه' || c.type == _selectedFilter;
      final okSearch = q.isEmpty ||
          _norm(c.title).contains(q) ||
          _norm(c.englishTitle).contains(q) ||
          _norm(c.instructor).contains(q) ||
          _norm(c.code).contains(q);
      return okType && okSearch;
    }).toList();
  }

  @override
  Widget build(BuildContext context) {
    final cs = Theme.of(context).colorScheme;
    final courses = _filtered;

    return Directionality(
      textDirection: TextDirection.rtl,
      child: Scaffold(
        appBar: AppBar(
          title: Text(
            sample ? 'دروس • نمونه آزمایشی' : 'فهرست دروس دانشگاهی',
            style: TextStyle(fontSize: 16, fontWeight: FontWeight.bold),
          ),
          bottom: PreferredSize(
            preferredSize: const Size.fromHeight(48),
            child: ErpButton(onSuccess: _fetchCoursesFromServer),
          ),
          actions: [
            if (!sample) IconButton(
              icon: const Icon(Icons.groups_outlined),
              tooltip: 'اساتید',
              onPressed: () => Navigator.push(
                context,
                MaterialPageRoute(builder: (_) => const InstructorListScreen()),
              ),
            ),
            IconButton(
              icon: const Icon(Icons.refresh),
              tooltip: 'بروزرسانی از سرور',
              onPressed: _fetchCoursesFromServer,
            ),
          ],
        ),
        body: Center(
          child: ConstrainedBox(
            constraints: const BoxConstraints(maxWidth: 700),
            child: _isLoading
                ? const Center(child: CircularProgressIndicator())
                : _errorMessage != null
                    ? Center(
                        child: Column(
                          mainAxisAlignment: MainAxisAlignment.center,
                          children: [
                            const Icon(Icons.cloud_off, size: 64, color: Colors.grey),
                            const SizedBox(height: 16),
                            Text(_errorMessage!, style: const TextStyle(fontSize: 14)),
                            const SizedBox(height: 12),
                            ElevatedButton.icon(
                              onPressed: _fetchCoursesFromServer,
                              icon: const Icon(Icons.refresh),
                              label: const Text('تلاش مجدد'),
                            ),
                          ],
                        ),
                      )
                    : RefreshIndicator(
                        onRefresh: _fetchCoursesFromServer,
                        child: Column(
                          children: [
                            Padding(
                              padding: const EdgeInsets.fromLTRB(16, 12, 16, 8),
                              child: TextField(
                                onChanged: (v) => setState(() => _query = v),
                                decoration: InputDecoration(
                                  hintText: 'جستجوی نام درس، استاد یا کد درس...',
                                  hintStyle: const TextStyle(fontSize: 13),
                                  suffixIcon: const Icon(Icons.search),
                                  filled: true,
                                  fillColor: cs.surfaceContainer,
                                  contentPadding: const EdgeInsets.symmetric(vertical: 16),
                                  border: OutlineInputBorder(
                                    borderRadius: BorderRadius.circular(16),
                                    borderSide: BorderSide(
                                        color: cs.outlineVariant.withOpacity(0.5)),
                                  ),
                                  enabledBorder: OutlineInputBorder(
                                    borderRadius: BorderRadius.circular(16),
                                    borderSide: BorderSide(
                                        color: cs.outlineVariant.withOpacity(0.5)),
                                  ),
                                ),
                              ),
                            ),
                            SingleChildScrollView(
                              scrollDirection: Axis.horizontal,
                              padding: const EdgeInsets.symmetric(horizontal: 16),
                              child: Row(
                                children: _filters.map((f) {
                                  return Padding(
                                    padding: const EdgeInsetsDirectional.only(end: 8),
                                    child: ChoiceChip(
                                      label: Text(f),
                                      selected: _selectedFilter == f,
                                      showCheckmark: false,
                                      shape: RoundedRectangleBorder(
                                        borderRadius: BorderRadius.circular(20),
                                      ),
                                      onSelected: (_) =>
                                          setState(() => _selectedFilter = f),
                                    ),
                                  );
                                }).toList(),
                              ),
                            ),
                            Padding(
                              padding: const EdgeInsets.fromLTRB(16, 12, 16, 4),
                              child: Align(
                                alignment: AlignmentDirectional.centerStart,
                                child: Text(
                                  sample ? '${courses.length} درس آزمایشی' : 'تعداد دروس دریافتی از سرور: ${courses.length} درس',
                                  style: TextStyle(
                                    fontSize: 11,
                                    color: cs.onSurface.withOpacity(0.6),
                                  ),
                                ),
                              ),
                            ),
                            Expanded(
                              child: courses.isEmpty
                                  ? const Center(child: Text('درسی پیدا نشد'))
                                  : ListView.separated(
                                      padding: const EdgeInsets.all(16),
                                      itemCount: courses.length,
                                      separatorBuilder: (_, __) =>
                                          const SizedBox(height: 12),
                                      itemBuilder: (context, i) {
                                        final course = courses[i];
                                        return CourseCard(
                                          course: course,
                                          onTap: () {
                                            if (sample) {
                                              showDialog<void>(context: context, builder: (c) =>
                                                AlertDialog(title: Text(course.title),
                                                  content: Text([course.accessStatus.label,
                                                    course.instructor, course.summary, course.program].join('\n')),
                                                  actions: [TextButton(onPressed: () => Navigator.pop(c),
                                                    child: const Text('بستن'))]));
                                              return;
                                            }
                                            DashboardApiService().recordVisit(
                                              course.id,
                                              course.title,
                                              course.instructor,
                                            );
                                            Navigator.push(
                                              context,
                                              MaterialPageRoute(
                                                builder: (_) => CourseDetailScreen(
                                                  enrollment: course,
                                                  courseId: course.id,
                                                  title: course.title,
                                                  instructor: course.instructor,
                                                ),
                                              ),
                                            );
                                          },
                                        );
                                      },
                                    ),
                            ),
                          ],
                        ),
                      ),
          ),
        ),
      ),
    );
  }
}