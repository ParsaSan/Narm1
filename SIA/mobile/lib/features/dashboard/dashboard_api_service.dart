import 'dart:convert';
import '../../core/network/api_client.dart';
import '../tasks/tasks.dart';
import '../../core/config/api_config.dart';
import '../../core/network/auth_http_client.dart';
import 'dashboard_models.dart';

class DashboardApiService {
  static String get baseUrl => '${ApiConfig.baseUrl}${ApiConfig.dashboardPath}';

  DashboardApiService({ApiClient? api, TaskRepository? tasks})
      : _api = api ?? ApiClient(), _tasks = tasks;

  final ApiClient _api;
  final TaskRepository? _tasks;

  Future<DashboardStatsModel> fetchStats() async =>
      DashboardStatsModel.fromJson(await _api.get('${ApiConfig.dashboardPath}/stats'));

  Future<List<Task>> fetchUpcoming() async {
    final rows = await (_tasks ?? ApiTasks(_api, () => true)).list(upcoming: true);
    final now = DateTime.now();
    return rows.where((t) => t.stage != Stage.done && (t.due?.isAfter(now) ?? false))
        .toList()..sort((a, b) => a.due!.compareTo(b.due!));
  }

  // ۲. دریافت بنرها
  Future<List<BannerModel>> fetchBanners() async {
    final data = await _api.getList('${ApiConfig.dashboardPath}/banners');
    return data.map((item) => BannerModel.fromJson(item)).toList();
  }

  // ۳. دریافت ۳ درس اخیراً بازدیدشده
  Future<List<RecentCourseModel>> fetchRecentCourses() async {
    final data = await _api.getList('${ApiConfig.dashboardPath}/recent-courses');
    return data.map((item) => RecentCourseModel.fromJson(item)).toList();
  }

  // ۴. ارسال کلیک و بازدید درس به سرور
  Future<void> recordVisit(int courseId, String title, String instructor) async {
    try {
      await authHttp.post(
        Uri.parse('$baseUrl/recent-courses/visit'),
        headers: {'Content-Type': 'application/json; charset=UTF-8'},
        body: json.encode({
          'id': courseId,
          'title': title,
          'instructor': instructor,
        }),
      );
    } catch (_) {}
  }
}