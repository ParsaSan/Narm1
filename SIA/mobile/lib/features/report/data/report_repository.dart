import 'dart:async';
import 'dart:convert';

import 'package:http/http.dart' as http;

import '../../../core/config/api_config.dart';
import '../../../core/network/api_exception.dart';
import '../../../core/network/auth_http_client.dart';
import 'report_models.dart';

class ReportRepository {
  ReportRepository([http.Client? client]) : _client = client ?? authHttp;

  final http.Client _client;

  Future<ReportItem> createReport({
    required ReportTargetType targetType,
    required int targetId,
    required String reason,
  }) async {
    final uri = Uri.parse('${ApiConfig.baseUrl}${ApiConfig.reportsPath}');

    final http.Response response;
    try {
      response = await _client
          .post(
            uri,
            headers: {
              'Content-Type': 'application/json; charset=UTF-8',
              'Accept': 'application/json',
            },
            body: jsonEncode({
              'targetType': targetType.apiValue,
              'targetId': targetId,
              'reason': reason,
            }),
          )
          .timeout(ApiConfig.timeout);
    } on TimeoutException {
      throw const ApiException('پاسخی از سرور نرسید. دوباره تلاش کنید.');
    } on http.ClientException {
      throw const ApiException('اتصال به سرور برقرار نشد.');
    }

    if (response.statusCode < 200 || response.statusCode >= 300) {
      throw ApiException(
        _extractErrorMessage(response),
        statusCode: response.statusCode,
      );
    }

    final data = jsonDecode(utf8.decode(response.bodyBytes));
    return ReportItem.fromJson(data as Map<String, dynamic>);
  }

  Future<List<ReportItem>> fetchAdminReports({ReportStatus? status}) async {
    final uri = Uri.parse('${ApiConfig.baseUrl}${ApiConfig.adminReportsPath}')
        .replace(
      queryParameters:
          status == null ? null : {'status': status.apiValue},
    );

    final http.Response response;
    try {
      response = await _client.get(uri).timeout(ApiConfig.timeout);
    } on TimeoutException {
      throw const ApiException('پاسخی از سرور نرسید. دوباره تلاش کنید.');
    } on http.ClientException {
      throw const ApiException('اتصال به سرور برقرار نشد.');
    }

    if (response.statusCode != 200) {
      throw ApiException(
        _extractErrorMessage(response),
        statusCode: response.statusCode,
      );
    }

    final List<dynamic> list = jsonDecode(utf8.decode(response.bodyBytes));
    return list
        .map((e) => ReportItem.fromJson(e as Map<String, dynamic>))
        .toList();
  }

  Future<ReportItem> resolveReport({
    required int reportId,
    required ReportAction action,
    String? note,
  }) async {
    final uri = Uri.parse(
      '${ApiConfig.baseUrl}${ApiConfig.adminReportsPath}/$reportId',
    );

    final http.Response response;
    try {
      response = await _client
          .patch(
            uri,
            headers: {
              'Content-Type': 'application/json; charset=UTF-8',
              'Accept': 'application/json',
            },
            body: jsonEncode({
              'action': action.apiValue,
              if (note != null && note.trim().isNotEmpty) 'note': note.trim(),
            }),
          )
          .timeout(ApiConfig.timeout);
    } on TimeoutException {
      throw const ApiException('پاسخی از سرور نرسید. دوباره تلاش کنید.');
    } on http.ClientException {
      throw const ApiException('اتصال به سرور برقرار نشد.');
    }

    if (response.statusCode != 200) {
      throw ApiException(
        _extractErrorMessage(response),
        statusCode: response.statusCode,
      );
    }

    final data = jsonDecode(utf8.decode(response.bodyBytes));
    return ReportItem.fromJson(data as Map<String, dynamic>);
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
      return 'شما اجازه انجام این عملیات را ندارید.';
    }
    if (response.statusCode == 409) {
      return 'این گزارش قبلاً ثبت شده است.';
    }
    return ApiException.defaultMessage(response.statusCode);
  }
}