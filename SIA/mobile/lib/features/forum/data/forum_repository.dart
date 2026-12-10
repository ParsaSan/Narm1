import 'dart:async';
import 'dart:convert';

import 'package:http/http.dart' as http;

import '../../../core/config/api_config.dart';
import '../../../core/network/api_exception.dart';
import '../../../core/network/auth_http_client.dart';
import 'forum_models.dart';

class ForumRepository {
  ForumRepository([http.Client? client]) : _client = client ?? authHttp;

  final http.Client _client;

  Future<PagedResult<ForumThreadItem>> fetchThreads(
    int courseId, {
    int page = 0,
    int size = 15,
  }) async {
    final uri = Uri.parse(
      '${ApiConfig.baseUrl}${ApiConfig.coursesPath}/$courseId/threads',
    ).replace(queryParameters: {
      'page': page.toString(),
      'size': size.toString(),
    });

    final response = await _send(() => _client.get(uri));
    if (response.statusCode != 200) {
      throw ApiException(
        _extractErrorMessage(response),
        statusCode: response.statusCode,
      );
    }

    final data = jsonDecode(utf8.decode(response.bodyBytes));
    return PagedResult.fromJson(
      data as Map<String, dynamic>,
      ForumThreadItem.fromJson,
    );
  }

  Future<ForumThreadItem> createThread({
    required int courseId,
    required String title,
    required String content,
  }) async {
    final uri = Uri.parse(
      '${ApiConfig.baseUrl}${ApiConfig.coursesPath}/$courseId/threads',
    );

    final response = await _send(
      () => _client.post(
        uri,
        headers: {
          'Content-Type': 'application/json; charset=UTF-8',
          'Accept': 'application/json',
        },
        body: jsonEncode({
          'title': title,
          'content': content,
        }),
      ),
    );

    if (response.statusCode < 200 || response.statusCode >= 300) {
      throw ApiException(
        _extractErrorMessage(response),
        statusCode: response.statusCode,
      );
    }

    final data = jsonDecode(utf8.decode(response.bodyBytes));
    return ForumThreadItem.fromJson(data as Map<String, dynamic>);
  }

  Future<ForumThreadDetail> fetchThreadDetail(
    int threadId, {
    int page = 0,
    int size = 20,
  }) async {
    final uri = Uri.parse(
      '${ApiConfig.baseUrl}${ApiConfig.threadsPath}/$threadId',
    ).replace(queryParameters: {
      'page': page.toString(),
      'size': size.toString(),
    });

    final response = await _send(() => _client.get(uri));
    if (response.statusCode != 200) {
      throw ApiException(
        _extractErrorMessage(response),
        statusCode: response.statusCode,
      );
    }

    final data = jsonDecode(utf8.decode(response.bodyBytes));
    return ForumThreadDetail.fromJson(data as Map<String, dynamic>);
  }

  Future<void> deleteThread(int threadId) async {
    final uri = Uri.parse(
      '${ApiConfig.baseUrl}${ApiConfig.threadsPath}/$threadId',
    );

    final response = await _send(() => _client.delete(uri));
    if (response.statusCode < 200 || response.statusCode >= 300) {
      throw ApiException(
        _extractErrorMessage(response),
        statusCode: response.statusCode,
      );
    }
  }

  Future<ForumPostItem> createPost({
    required int threadId,
    required String content,
    int? parentPostId,
  }) async {
    final uri = Uri.parse(
      '${ApiConfig.baseUrl}${ApiConfig.threadsPath}/$threadId/posts',
    );

    final response = await _send(
      () => _client.post(
        uri,
        headers: {
          'Content-Type': 'application/json; charset=UTF-8',
          'Accept': 'application/json',
        },
        body: jsonEncode({
          'content': content,
          if (parentPostId != null) 'parentPostId': parentPostId,
        }),
      ),
    );

    if (response.statusCode < 200 || response.statusCode >= 300) {
      throw ApiException(
        _extractErrorMessage(response),
        statusCode: response.statusCode,
      );
    }

    final data = jsonDecode(utf8.decode(response.bodyBytes));
    return ForumPostItem.fromJson(data as Map<String, dynamic>);
  }

  Future<void> deletePost(int postId) async {
    final uri = Uri.parse('${ApiConfig.baseUrl}/posts/$postId');

    final response = await _send(() => _client.delete(uri));
    if (response.statusCode < 200 || response.statusCode >= 300) {
      throw ApiException(
        _extractErrorMessage(response),
        statusCode: response.statusCode,
      );
    }
  }

  Future<http.Response> _send(Future<http.Response> Function() call) async {
    try {
      return await call().timeout(ApiConfig.timeout);
    } on TimeoutException {
      throw const ApiException('پاسخی از سرور نرسید. دوباره تلاش کنید.');
    } on http.ClientException {
      throw const ApiException(
        'اتصال به سرور برقرار نشد. مطمئن شوید بک‌اند روشن است.',
      );
    }
  }

  String _extractErrorMessage(http.Response response) {
    try {
      final decoded = jsonDecode(utf8.decode(response.bodyBytes));
      if (decoded is Map<String, dynamic>) {
        final msg = decoded['message']?.toString().trim();
        if (msg != null && msg.isNotEmpty) return msg;
      }
    } catch (_) {}

    if (response.statusCode == 401) {
      return 'نشست شما منقضی شده است. دوباره وارد شوید.';
    }
    if (response.statusCode == 403) {
      return 'برای نوشتن در تالار باید این درس را گذرانده یا اخذ کرده باشید.';
    }
    return ApiException.defaultMessage(response.statusCode);
  }
}