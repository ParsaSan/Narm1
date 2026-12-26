import 'package:flutter/material.dart';

import '../../../core/network/api_exception.dart';
import '../../../core/theme/app_colors.dart';
import '../../../core/utils/file_saver.dart';
import '../../auth/state/auth_controller.dart';
import '../../dashboard/dashboard_api_service.dart';
import '../../forum/presentation/forum_tab.dart';
import '../../resource/data/resource_model.dart';
import '../../resource/data/resource_repository.dart';
import '../../resource/presentation/widgets/resource_card.dart';
import '../data/course_model.dart';
import '../data/course_api_service.dart';
import '../data/course_detail_api_service.dart';

import '../../review/presentation/reviews_tab.dart';
class CourseDetailScreen extends StatefulWidget {
  final DashboardApiService? dashboard;
  final Course? enrollment;
  final int courseId;
  final String title;
  final String instructor;

  const CourseDetailScreen({
    Key? key,
    this.enrollment,
    this.dashboard,
    required this.courseId,
    required this.title,
    required this.instructor,
  }) : super(key: key);

  @override
  State<CourseDetailScreen> createState() => _CourseDetailScreenState();
}

class _CourseDetailScreenState extends State<CourseDetailScreen>
    with SingleTickerProviderStateMixin {
  static const Color bgColor = Color(0xFF070D1E);
  static const Color cardColor = Color(0xFF0E1B38);
  static const Color primaryBlue = Color(0xFF1D4ED8);
  static const Color memberGreen = Color(0xFF059669);

  final _api = CourseDetailApiService();
  final _resourceRepo = ResourceRepository();
  late TabController _tabController;

  CourseDetail? _course;
  bool _isLoading = true;
  String? _error;

  List<ResourceItem> _resources = [];
  bool _isLoadingResources = true;
  String? _resourcesError;
  final Set<int> _downloadingIds = {};

  @override
  void initState() {
    super.initState();
    _tabController = TabController(length: 4, vsync: this);
    _recordVisit();
    _loadCourse();
    _loadResources();
  }

  Future<void> _recordVisit() async {
    try {
      await (widget.dashboard ?? DashboardApiService())
          .recordVisit(widget.courseId, widget.title, widget.instructor);
    } catch (_) {
      // A history failure must not block the course itself.
      if (mounted && ModalRoute.of(context)?.isCurrent == true) {
        ScaffoldMessenger.of(context).showSnackBar(
          const SnackBar(content: Text('ثبت بازدید درس ممکن نشد')),
        );
      }
    }
  }

  Course? enrollment;
  bool get allowed => enrollment?.canContribute ?? false;

  Future<void> _loadCourse() async {
    setState(() {
      _isLoading = true;
      _error = null;
    });
    try {
      final userId = authController.user?.id;
      final c = await _api.getDetail(widget.courseId, userId: userId);
      if (!mounted) return;
      setState(() {
        _course = c;
        enrollment = widget.enrollment;
        _isLoading = false;
      });
      // Recent-course navigation supplies only an ID. Detail.enrolled is
      // membership, not an academic status or contribution permission.
      if (widget.enrollment == null) {
        try {
          final rows = await CourseApiService.fetchCourses();
          if (!mounted || authController.user?.id != userId) return;
          setState(() => enrollment = rows.where((e) => e.id == widget.courseId).firstOrNull);
        } catch (_) {
          // General details remain readable without enrollment data.
        }
      }
    } catch (e) {
      if (!mounted) return;
      setState(() {
        _error = e.toString().replaceFirst('Exception: ', '');
        _isLoading = false;
      });
    }
  }

  Future<void> _loadResources() async {
    setState(() {
      _isLoadingResources = true;
      _resourcesError = null;
    });
    try {
      final currentUserId = authController.user?.id;
      final list = await _resourceRepo.fetchResources(
        courseId: widget.courseId,
        currentUserId: currentUserId,
      );
      if (!mounted) return;
      setState(() {
        _resources = list;
        _isLoadingResources = false;
      });
    } on ApiException catch (e) {
      if (!mounted) return;
      setState(() {
        _resourcesError = e.message;
        _isLoadingResources = false;
      });
    } catch (_) {
      if (!mounted) return;
      setState(() {
        _resourcesError = 'خطای غیرمنتظره در دریافت جزوه‌های این درس رخ داد.';
        _isLoadingResources = false;
      });
    }
  }

  Future<void> _handleDownload(ResourceItem item) async {
    setState(() => _downloadingIds.add(item.id));

    try {
      final currentUserId = authController.user?.id;
      final bytes = await _resourceRepo.downloadResource(
        item,
        currentUserId: currentUserId,
      );
      final fileName = buildSafeFileName(item.title, item.format);
      final savedPath = await saveAndOpenFile(
        bytes: bytes,
        fileName: fileName,
      );
      if (!mounted) return;

      ScaffoldMessenger.of(context).showSnackBar(
        SnackBar(
          backgroundColor: AppColors.teamBg,
          duration: const Duration(seconds: 4),
          content: Text(
            'فایل با موفقیت ذخیره شد:\n$savedPath',
            style: const TextStyle(color: AppColors.teamIcon),
          ),
        ),
      );
    } on ApiException catch (e) {
      if (!mounted) return;
      ScaffoldMessenger.of(context).showSnackBar(
        SnackBar(
          backgroundColor: AppColors.errorBg,
          content: Text(
            e.message,
            style: const TextStyle(color: AppColors.error),
          ),
        ),
      );
    } catch (_) {
      if (!mounted) return;
      ScaffoldMessenger.of(context).showSnackBar(
        const SnackBar(
          backgroundColor: AppColors.errorBg,
          content: Text(
            'خطا در ذخیره فایل روی دستگاه رخ داد.',
            style: TextStyle(color: AppColors.error),
          ),
        ),
      );
    } finally {
      if (mounted) {
        setState(() => _downloadingIds.remove(item.id));
      }
    }
  }

  Future<void> _handleDelete(ResourceItem item) async {
    final confirmed = await showDialog<bool>(
      context: context,
      builder: (context) => Directionality(
        textDirection: TextDirection.rtl,
        child: AlertDialog(
          backgroundColor: AppColors.surface,
          title: const Text('حذف جزوه', style: TextStyle(fontSize: 16)),
          content: Text(
            'آیا از حذف جزوه «${item.title}» مطمئن هستید؟ این عملیات قابل بازگشت نیست.',
            style: const TextStyle(fontSize: 13, color: AppColors.textSecondary),
          ),
          actions: [
            TextButton(
              onPressed: () => Navigator.pop(context, false),
              child: const Text('انصراف'),
            ),
            ElevatedButton(
              style: ElevatedButton.styleFrom(backgroundColor: AppColors.error),
              onPressed: () => Navigator.pop(context, true),
              child: const Text(
                'بله، حذف شود',
                style: TextStyle(color: AppColors.onError),
              ),
            ),
          ],
        ),
      ),
    );

    if (confirmed != true) return;

    try {
      await _resourceRepo.deleteResource(item.id);
      if (!mounted) return;
      ScaffoldMessenger.of(context).showSnackBar(
        const SnackBar(content: Text('جزوه با موفقیت حذف شد.')),
      );
      _loadResources();
    } on ApiException catch (e) {
      if (!mounted) return;
      ScaffoldMessenger.of(context).showSnackBar(
        SnackBar(
          backgroundColor: AppColors.errorBg,
          content: Text(
            e.message,
            style: const TextStyle(color: AppColors.error),
          ),
        ),
      );
    }
  }

  @override
  void dispose() {
    _tabController.dispose();
    super.dispose();
  }

  @override
  Widget build(BuildContext context) {
    return Directionality(
      textDirection: TextDirection.rtl,
      child: Scaffold(
        backgroundColor: bgColor,
        appBar: AppBar(
          backgroundColor: bgColor,
          elevation: 0,
          leading: IconButton(
            icon: const Icon(Icons.arrow_back_rounded,
                color: Colors.white, size: 22),
            onPressed: () => Navigator.pop(context),
          ),
        ),
        body: Column(
          children: [
            _buildCourseHeader(),
            _buildTabBar(),
            Expanded(
              child: TabBarView(
                controller: _tabController,
                children: [
                  _buildCourseInfoTab(),
                  _buildResourcesTab(),
                  ForumTab(
                    courseId: widget.courseId,
                    canWrite: allowed,
                  ),
                  ReviewsTab(
                    courseId: widget.courseId,
                    canContribute: allowed,
                  ),
                ],
              ),
            ),
          ],
        ),
      ),
    );
  }

  Widget _buildCourseHeader() {
    final c = _course;
    final title = c?.title ?? widget.title;
    final instructor = enrollment?.instructor.isNotEmpty == true
        ? enrollment!.instructor : c?.instructor.isNotEmpty == true
            ? c!.instructor : widget.instructor.isEmpty ? 'نامشخص' : widget.instructor;

    return Padding(
      padding: const EdgeInsets.symmetric(horizontal: 16, vertical: 12),
      child: Column(
        crossAxisAlignment: CrossAxisAlignment.start,
        children: [
          Row(
            mainAxisAlignment: MainAxisAlignment.spaceBetween,
            crossAxisAlignment: CrossAxisAlignment.start,
            children: [
              Expanded(
                child: Column(
                  crossAxisAlignment: CrossAxisAlignment.start,
                  children: [
                    Text(
                      title,
                      style: const TextStyle(
                          fontSize: 18,
                          fontWeight: FontWeight.bold,
                          color: Colors.white),
                    ),
                    const SizedBox(height: 6),
                    Text(
                      'مدرس: $instructor',
                      style: const TextStyle(
                          fontSize: 13,
                          color: Color(0xFF60A5FA),
                          fontWeight: FontWeight.w500),
                    ),
                  ],
                ),
              ),
              if (c != null)
                Container(
                  padding:
                      const EdgeInsets.symmetric(horizontal: 12, vertical: 8),
                  decoration: BoxDecoration(
                    color: c.enrolled ? memberGreen : const Color(0xFF1E293B),
                    borderRadius: BorderRadius.circular(10),
                  ),
                  child: Row(
                    mainAxisSize: MainAxisSize.min,
                    children: [
                      Icon(
                        c.enrolled ? Icons.check : Icons.info_outline,
                        color: c.enrolled ? Colors.white : Colors.white70,
                        size: 16,
                      ),
                      const SizedBox(width: 4),
                      Text(
                        enrollment?.accessStatus.label ?? 'نامشخص',
                        style: TextStyle(
                          color: c.enrolled ? Colors.white : Colors.white70,
                          fontSize: 12,
                          fontWeight: FontWeight.bold,
                        ),
                      ),
                    ],
                  ),
                ),
            ],
          ),
          if (c != null && c.location.isNotEmpty) ...[
            const SizedBox(height: 14),
            Wrap(
              spacing: 14,
              runSpacing: 6,
              children: [
                if (c.location.isNotEmpty)
                  _buildMeta(Icons.location_on_outlined, c.location),
              ],
            ),
          ],
        ],
      ),
    );
  }

  Widget _buildMeta(IconData icon, String text) {
    return Row(
      mainAxisSize: MainAxisSize.min,
      children: [
        Icon(icon, size: 14, color: Colors.white60),
        const SizedBox(width: 4),
        Flexible(
          child: Text(text,
              style: const TextStyle(fontSize: 11, color: Colors.white60)),
        ),
      ],
    );
  }

  Widget _buildTabBar() {
    return Container(
      decoration: const BoxDecoration(
        border: Border(bottom: BorderSide(color: Colors.white12, width: 1)),
      ),
      child: TabBar(
        controller: _tabController,
        isScrollable: true,
        tabAlignment: TabAlignment.start,
        indicatorColor: const Color(0xFF38BDF8),
        indicatorWeight: 3,
        labelColor: const Color(0xFF38BDF8),
        unselectedLabelColor: Colors.white60,
        labelStyle: const TextStyle(fontSize: 12, fontWeight: FontWeight.bold),
        unselectedLabelStyle: const TextStyle(fontSize: 12),
        tabs: const [
          Tab(text: 'اطلاعات درس'),
          Tab(text: 'منابع و جزوات'),
          Tab(text: 'تالار گفتگو'),
          Tab(text: 'ارزیابی استاد'),
        ],
      ),
    );
  }

  Widget _buildCourseInfoTab() {
    if (_isLoading) {
      return const Center(child: CircularProgressIndicator());
    }

    final c = _course;
    if (_error != null || c == null) {
      return Center(
        child: Padding(
          padding: const EdgeInsets.all(24),
          child: Column(
            mainAxisSize: MainAxisSize.min,
            children: [
              const Icon(Icons.wifi_off_rounded,
                  color: Colors.white54, size: 40),
              const SizedBox(height: 12),
              Text(
                _error ?? 'خطای نامشخص',
                textAlign: TextAlign.center,
                style: const TextStyle(color: Colors.white70, fontSize: 13),
              ),
              const SizedBox(height: 16),
              ElevatedButton.icon(
                onPressed: _loadCourse,
                icon: const Icon(Icons.refresh_rounded, size: 18),
                label: const Text('تلاش مجدد'),
                style: ElevatedButton.styleFrom(
                  backgroundColor: primaryBlue,
                  foregroundColor: Colors.white,
                ),
              ),
            ],
          ),
        ),
      );
    }

    return ListView(
      padding: const EdgeInsets.all(16),
      children: [
        _buildCard(
          title: 'برنامه درس',
          child: Text([
            enrollment?.summary ?? (c.units > 0 ? '${c.units} واحد • گروه نامشخص' : 'واحد و گروه نامشخص'),
            if (enrollment?.scheduleText.isNotEmpty == true)
              enrollment!.scheduleText
            else if (c.schedule.trim().isNotEmpty)
              c.schedule
            else
              enrollment?.program ?? 'برنامه ثبت نشده',
          ].join('\n')),
        ),
        const SizedBox(height: 16),
        _buildCard(
          title: 'درباره درس',
          child: Text(
            c.about.isEmpty ? 'توضیحاتی برای این درس ثبت نشده است.' : c.about,
            style:
                const TextStyle(fontSize: 12, height: 1.7, color: Colors.white70),
          ),
        ),
        const SizedBox(height: 16),
        _buildCard(
          title: 'سرفصل‌های آموزشی',
          child: c.chapters.isEmpty
              ? const Text(
                  'سرفصلی برای این درس ثبت نشده است.',
                  style: TextStyle(fontSize: 12, color: Colors.white54),
                )
              : Column(
                  children: List.generate(
                    c.chapters.length,
                    (index) => _buildChapterRow(index + 1, c.chapters[index]),
                  ),
                ),
        ),
      ],
    );
  }

  Widget _buildResourcesTab() {
    if (_isLoadingResources) {
      return const Center(child: CircularProgressIndicator());
    }

    if (_resourcesError != null) {
      return Center(
        child: Padding(
          padding: const EdgeInsets.all(24),
          child: Column(
            mainAxisSize: MainAxisSize.min,
            children: [
              const Icon(Icons.cloud_off_rounded,
                  color: AppColors.error, size: 48),
              const SizedBox(height: 12),
              Text(
                _resourcesError!,
                textAlign: TextAlign.center,
                style: const TextStyle(color: Colors.white70, fontSize: 13),
              ),
              const SizedBox(height: 16),
              ElevatedButton.icon(
                onPressed: _loadResources,
                icon: const Icon(Icons.refresh_rounded, size: 18),
                label: const Text('تلاش مجدد'),
                style: ElevatedButton.styleFrom(
                  backgroundColor: primaryBlue,
                  foregroundColor: Colors.white,
                ),
              ),
            ],
          ),
        ),
      );
    }

    if (_resources.isEmpty) {
      return Center(
        child: Padding(
          padding: const EdgeInsets.all(24),
          child: Column(
            mainAxisSize: MainAxisSize.min,
            children: [
              const Icon(Icons.library_books_outlined,
                  color: Colors.white54, size: 48),
              const SizedBox(height: 12),
              const Text(
                'هنوز جزوه‌ای برای این درس ثبت نشده است.',
                textAlign: TextAlign.center,
                style: TextStyle(color: Colors.white60, fontSize: 13),
              ),
              const SizedBox(height: 14),
              TextButton.icon(
                onPressed: _loadResources,
                icon: const Icon(Icons.refresh_rounded, size: 18),
                label: const Text('بروزرسانی'),
              ),
            ],
          ),
        ),
      );
    }

    final currentUserId = authController.user?.id;
    return RefreshIndicator(
      onRefresh: _loadResources,
      child: ListView.separated(
        padding: const EdgeInsets.all(16),
        itemCount: _resources.length,
        separatorBuilder: (_, __) => const SizedBox(height: 12),
        itemBuilder: (context, index) {
          final item = _resources[index];
          final isOwner =
              currentUserId != null && item.uploaderId == currentUserId;
          return ResourceCard(
            resource: item,
            isOwner: isOwner,
            isDownloading: _downloadingIds.contains(item.id),
            onDownload: () => _handleDownload(item),
            onDelete: isOwner ? () => _handleDelete(item) : null,
          );
        },
      ),
    );
  }

  Widget _buildCard({required String title, required Widget child}) {
    return Container(
      width: double.infinity,
      padding: const EdgeInsets.all(16),
      decoration: BoxDecoration(
        color: cardColor,
        borderRadius: BorderRadius.circular(16),
        border: Border.all(color: Colors.white.withOpacity(0.06)),
      ),
      child: Column(
        crossAxisAlignment: CrossAxisAlignment.start,
        children: [
          Text(title,
              style: const TextStyle(
                  fontSize: 14,
                  fontWeight: FontWeight.bold,
                  color: Colors.white)),
          const SizedBox(height: 12),
          child,
        ],
      ),
    );
  }

  Widget _buildChapterRow(int number, String text) {
    return Padding(
      padding: const EdgeInsets.symmetric(vertical: 8),
      child: Row(
        crossAxisAlignment: CrossAxisAlignment.start,
        children: [
          Container(
            width: 22,
            height: 22,
            decoration: const BoxDecoration(
              color: primaryBlue,
              shape: BoxShape.circle,
            ),
            alignment: Alignment.center,
            child: Text(
              '$number',
              style: const TextStyle(
                  color: Colors.white,
                  fontSize: 11,
                  fontWeight: FontWeight.bold),
            ),
          ),
          const SizedBox(width: 10),
          Expanded(
            child: Text(
              text,
              style: const TextStyle(
                  color: Colors.white, fontSize: 12, height: 1.5),
            ),
          ),
        ],
      ),
    );
  }

}