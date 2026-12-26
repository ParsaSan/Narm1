import 'dart:convert';

import 'package:flutter_test/flutter_test.dart';
import 'package:http/http.dart' as http;
import 'package:http/testing.dart';
import 'package:mobile/core/network/api_client.dart';
import 'package:mobile/core/network/api_exception.dart';
import 'package:mobile/core/network/auth_http_client.dart';
import 'package:mobile/features/tasks/tasks.dart';
import 'package:shared_preferences/shared_preferences.dart';

void main() {
  TestWidgetsFlutterBinding.ensureInitialized();
  const task = {
    'id': 42,
    'title': 'تمرین',
    'description': 'فصل اول',
    'type': 'ASSIGNMENT',
    'status': 'DOING',
    'source': 'MANUAL',
    'courseId': 7,
    'courseName': 'ریاضی',
    'dueDate': '2030-01-02T10:30:00',
    'externalId': null,
  };

  ApiTasks repository(MockClientHandler handler) {
    SharedPreferences.setMockInitialValues({'auth_token': 'test-token'});
    final client = AuthHttpClient(
      MockClient((request) async {
        expect(request.headers['Authorization'], 'Bearer test-token');
        return handler(request);
      }),
    );
    addTearDown(client.close);
    return ApiTasks(ApiClient(client: client), () => true);
  }

  test(
    'manual task requests preserve course and use TaskRequest fields',
    () async {
      final calls = <String>[];
      final repo = repository((r) async {
        calls.add('${r.method} ${r.url.path}');
        if (r.method == 'GET') {
          return http.Response.bytes(utf8.encode(jsonEncode([task])), 200);
        }
        if (r.method == 'DELETE') return http.Response('', 204);
        final creating = r.method == 'POST';
        expect(jsonDecode(r.body), {
          'title': creating ? 'new' : 'تمرین',
          'description': creating ? '' : 'فصل اول',
          'type': creating ? 'PERSONAL' : 'ASSIGNMENT',
          'dueDate': creating ? null : '2030-01-02T10:30:00.000',
          'courseId': creating ? null : 7,
        });
        return http.Response.bytes(
            utf8.encode(jsonEncode(task)), creating ? 201 : 200);
      });
      await repo.save(const Task(0, 'new', null));
      final item = (await repo.list()).single;
      expect(item.stage, Stage.doing);
      expect(item.course, 'ریاضی');
      await repo.save(item);
      await repo.remove(item);
      expect(calls, [
        'POST /api/tasks',
        'GET /api/tasks',
        'PUT /api/tasks/42',
        'DELETE /api/tasks/42',
      ]);
    },
  );

  test('upcoming LMS tasks only allow status updates', () async {
    final calls = <String>[];
    final repo = repository((r) async {
      calls.add('${r.method} ${r.url.path}');
      final lms = {...task, 'source': 'LMS', 'courseId': null};
      if (r.method == 'GET') {
        return http.Response.bytes(utf8.encode(jsonEncode([lms])), 200);
      }
      expect(jsonDecode(r.body), {'status': 'DONE'});
      return http.Response.bytes(
          utf8.encode(jsonEncode({...lms, 'status': 'DONE'})), 200);
    });
    final item = (await repo.list(upcoming: true)).single;
    await expectLater(repo.save(item), throwsStateError);
    await expectLater(repo.remove(item), throwsStateError);
    await repo.status(item, Stage.done);
    expect(calls, ['GET /api/tasks/upcoming', 'PATCH /api/tasks/42/status']);
  });

  test('server errors propagate without demo data', () async {
    final repo = repository((_) async => http.Response('{}', 403));
    await expectLater(repo.list(), throwsA(isA<ApiException>()));
  });
}
