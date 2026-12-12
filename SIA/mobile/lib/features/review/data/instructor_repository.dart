import '../../../core/network/api_client.dart';
import 'instructor_models.dart';

abstract class InstructorRepository {
  Future<List<InstructorItem>> fetchAll();
}

/// نسخهٔ Mock برای تست بدون بک
class MockInstructorRepository implements InstructorRepository {
  @override
  Future<List<InstructorItem>> fetchAll() async {
    await Future.delayed(const Duration(milliseconds: 400));
    return const [
      InstructorItem(id: 1, name: 'ابراهیم صحافی‌زاده', average: 4.5, count: 17, courses: ['مهندسی نرم‌افزار ۱']),
      InstructorItem(id: 2, name: 'سعید طلعتیان آزاد', average: 3.8, count: 12, courses: ['طراحی پایگاه داده‌ها']),
      InstructorItem(id: 3, name: 'مریم روشن', average: 4.1, count: 9, courses: ['سیستم‌های عامل']),
      InstructorItem(id: 4, name: 'استاد بدون نظر', average: 0, count: 0),
    ];
  }
}

/// نسخهٔ واقعی: GET /instructors
class ApiInstructorRepository implements InstructorRepository {
  ApiInstructorRepository({ApiClient? client}) : _api = client ?? ApiClient();

  final ApiClient _api;

  @override
  Future<List<InstructorItem>> fetchAll() async {
    final list = await _api.getList('/instructors');
    return list
        .whereType<Map<String, dynamic>>()
        .map(InstructorItem.fromJson)
        .toList();
  }
}