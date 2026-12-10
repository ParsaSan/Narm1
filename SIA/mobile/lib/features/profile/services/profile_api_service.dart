import 'dart:convert';
import '../../../core/config/api_config.dart';
import '../../../core/network/auth_http_client.dart';
import '../models/student_profile_model.dart';

class ProfileApiService {
  static String get baseUrl => '${ApiConfig.baseUrl}/profile';
  static const Duration _timeout = Duration(seconds: 10);

  Future<StudentProfile> getProfile(int userId) async {
    try {
      final response = await authHttp
          .get(Uri.parse('$baseUrl/$userId'))
          .timeout(_timeout);

      if (response.statusCode == 200) {
        final data = jsonDecode(utf8.decode(response.bodyBytes));
        return StudentProfile.fromJson(data as Map<String, dynamic>);
      }
      throw Exception('خطا در دریافت پروفایل (کد ${response.statusCode})');
    } on Exception catch (e) {
      throw Exception(_cleanMessage(e, 'اتصال به سرور برقرار نشد'));
    }
  }

  Future<StudentProfile> updateProfile(int userId, StudentProfile profile) async {
    try {
      final response = await authHttp
          .put(
            Uri.parse('$baseUrl/$userId'),
            headers: {'Content-Type': 'application/json; charset=UTF-8'},
            body: jsonEncode(profile.toUpdateJson()),
          )
          .timeout(_timeout);

      if (response.statusCode == 200) {
        final data = jsonDecode(utf8.decode(response.bodyBytes));
        return StudentProfile.fromJson(data as Map<String, dynamic>);
      }
      if (response.statusCode == 400) {
        throw Exception('اطلاعات واردشده معتبر نیست');
      }
      throw Exception('خطا در ذخیره پروفایل (کد ${response.statusCode})');
    } on Exception catch (e) {
      throw Exception(_cleanMessage(e, 'اتصال به سرور برقرار نشد'));
    }
  }

  String _cleanMessage(Object e, String fallback) {
    final text = e.toString().replaceFirst('Exception: ', '');
    if (text.contains('SocketException') ||
        text.contains('TimeoutException') ||
        text.contains('ClientException')) {
      return fallback;
    }
    return text;
  }
}