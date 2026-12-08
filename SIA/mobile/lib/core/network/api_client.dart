import 'dart:async';
import 'dart:convert';

import 'package:http/http.dart' as http;

import '../config/api_config.dart';
import 'api_exception.dart';
import 'auth_http_client.dart';

class ApiClient {
  ApiClient({http.Client? client}) : _client = client ?? authHttp;

  final http.Client _client;

  static const _jsonHeaders = {
    'Content-Type': 'application/json; charset=UTF-8',
    'Accept': 'application/json',
  };

  /// GET که پاسخش یک آبجکت JSON است. [query] اختیاری است.
  Future<Map<String, dynamic>> get(
    String path, {
    Map<String, String>? query,
  }) async {
    final response = await _send(
      () => _client.get(_uri(path, query), headers: _jsonHeaders),
    );
    return _decodeMap(response);
  }

  /// GET که پاسخش یک لیست JSON است (مثل لیست دروس یا نظرها).
  Future<List<dynamic>> getList(
    String path, {
    Map<String, String>? query,
  }) async {
    final response = await _send(
      () => _client.get(_uri(path, query), headers: _jsonHeaders),
    );
    return _decodeList(response);
  }

  /// درخواست POST با بدنهٔ JSON.
  Future<Map<String, dynamic>> post(String path, Map<String, dynamic> body) async {
    final response = await _send(
      () => _client.post(
        _uri(path),
        headers: _jsonHeaders,
        body: jsonEncode(body),
      ),
    );
    return _decodeMap(response);
  }

  /// درخواست PUT با بدنهٔ JSON.
  Future<Map<String, dynamic>> put(String path, Map<String, dynamic> body) async {
    final response = await _send(
      () => _client.put(
        _uri(path),
        headers: _jsonHeaders,
        body: jsonEncode(body),
      ),
    );
    return _decodeMap(response);
  }

  /// درخواست PATCH با بدنهٔ JSON (بدنه اختیاری است، مثلاً برای «خوانده شد»).
  Future<Map<String, dynamic>> patch(
    String path, [
    Map<String, dynamic>? body,
  ]) async {
    final response = await _send(
      () => _client.patch(
        _uri(path),
        headers: _jsonHeaders,
        body: jsonEncode(body ?? {}),
      ),
    );
    return _decodeMap(response);
  }

  /// درخواست DELETE. پاسخ ۲۰۴ (بدون بدنه) مشکلی ندارد.
  Future<void> delete(String path) async {
    await _send(() => _client.delete(_uri(path), headers: _jsonHeaders));
  }

  // ---------------------------------------------------------------------------

  Uri _uri(String path, [Map<String, String>? query]) {
    final uri = Uri.parse('${ApiConfig.baseUrl}$path');
    if (query == null || query.isEmpty) return uri;
    return uri.replace(queryParameters: query);
  }

  /// همهٔ درخواست‌ها از اینجا رد می‌شوند: timeout، خطای شبکه و کد وضعیت.
  Future<http.Response> _send(Future<http.Response> Function() request) async {
    final http.Response response;
    try {
      response = await request().timeout(ApiConfig.timeout);
    } on TimeoutException {
      throw const ApiException(
        'پاسخی از سرور نرسید. مطمئن شوید بک‌اند روشن است و دوباره تلاش کنید.',
      );
    } on http.ClientException {
      throw const ApiException(
        'اتصال به سرور برقرار نشد. مطمئن شوید بک‌اند روشن است.',
      );
    }

    if (response.statusCode < 200 || response.statusCode >= 300) {
      throw ApiException(
        ApiException.defaultMessage(response.statusCode),
        statusCode: response.statusCode,
      );
    }
    return response;
  }

  Map<String, dynamic> _decodeMap(http.Response response) {
    if (response.bodyBytes.isEmpty) return {};
    try {
      final data = jsonDecode(utf8.decode(response.bodyBytes));
      return data is Map<String, dynamic> ? data : {};
    } on FormatException {
      return {};
    }
  }

  List<dynamic> _decodeList(http.Response response) {
    if (response.bodyBytes.isEmpty) return [];
    try {
      final data = jsonDecode(utf8.decode(response.bodyBytes));
      return data is List<dynamic> ? data : [];
    } on FormatException {
      return [];
    }
  }
}