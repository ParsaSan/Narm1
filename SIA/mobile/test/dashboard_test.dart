import 'dart:async';
import 'dart:convert';

import 'package:http/http.dart' as http;
import 'package:http/testing.dart';
import 'package:shared_preferences/shared_preferences.dart';
import 'package:mobile/core/network/api_client.dart';
import 'package:mobile/features/course/presentation/course_detail_screen.dart';

import 'package:flutter/material.dart';
import 'package:flutter_test/flutter_test.dart';
import 'package:mobile/features/dashboard/dashboard_api_service.dart';
import 'package:mobile/features/dashboard/dashboard_models.dart';
import 'package:mobile/features/dashboard/dashboard_screen.dart';
import 'package:mobile/features/tasks/tasks.dart';

class FakeDashboard extends DashboardApiService {
  final stats = Completer<DashboardStatsModel>();
  final upcoming = Completer<List<Task>>();
  @override
  Future<DashboardStatsModel> fetchStats() => stats.future;
  @override
  Future<List<Task>> fetchUpcoming() => upcoming.future;
  @override
  Future<List<BannerModel>> fetchBanners() async => [];
  @override
  Future<List<RecentCourseModel>> fetchRecentCourses() async => [];
}

void main() {
  testWidgets('performance opens vertical bars scaled to API grades', (tester) async {
    final api = FakeDashboard();
    api.stats.complete(DashboardStatsModel.fromJson({
      'cumulativeGpa': 16.25,
      'pastTermGpas': [10, null, 18],
    }));
    api.upcoming.complete([]);
    await tester.pumpWidget(MaterialApp(home: DashboardScreen(service: api)));
    await tester.pumpAndSettle();
    expect(find.text('16.25'), findsOneWidget);
    expect(find.text('18.00'), findsNothing);
    await tester.tap(find.text('عملکرد تحصیلی'));
    await tester.pumpAndSettle();
    expect(find.text('10.00'), findsOneWidget);
    expect(find.text('18.00'), findsOneWidget);
    final bars = find.descendant(of: find.byType(AlertDialog), matching:
      find.byWidgetPredicate((w) => w is Container && w.decoration is BoxDecoration &&
        (w.decoration as BoxDecoration).gradient != null));
    expect(bars, findsNWidgets(2));
    expect(tester.getSize(bars.first), const Size(24, 55));
    expect(tester.getSize(bars.last), const Size(24, 99));
    expect(tester.getBottomLeft(bars.first).dy, tester.getBottomLeft(bars.last).dy);
  });

  testWidgets('course id survives navigation and late visit refreshes history', (tester) async {
    SharedPreferences.setMockInitialValues({});
    final visit = Completer<void>();
    final posts = <http.Request>[];
    final client = MockClient((request) async {
      final path = request.url.path;
      if (request.method == 'POST') {
        posts.add(request);
        await visit.future;
        return http.Response('{}', 200);
      }
      if (path.endsWith('/recent-courses')) {
        return http.Response(jsonEncode([{
          'id': 42, 'courseId': 7, 'instructor': 'Ali',
          'title': visit.isCompleted ? 'Updated' : 'Math',
        }]), 200);
      }
      return http.Response(path.endsWith('/stats') ? '{}' : '[]', 200);
    });
    final api = DashboardApiService(api: ApiClient(client: client));
    await tester.pumpWidget(MaterialApp(home: DashboardScreen(service: api)));
    await tester.pumpAndSettle();
    expect(find.text('همه دروس'), findsOneWidget);
    await tester.ensureVisible(find.text('Math'));
    await tester.tap(find.text('Math'));
    await tester.pump();
    await tester.pump(const Duration(milliseconds: 350));
    final detail = find.byType(CourseDetailScreen);
    expect(tester.widget<CourseDetailScreen>(detail).courseId, 7);
    expect(posts.single.url.path, '/api/dashboard/recent-courses/visit');
    expect(jsonDecode(posts.single.body), {
      'courseId': 7, 'title': 'Math', 'instructor': 'Ali',
    });
    Navigator.pop(tester.element(detail));
    await tester.pumpAndSettle();
    expect(find.text('Math'), findsOneWidget);
    visit.complete();
    await tester.pump();
    await tester.pumpAndSettle();
    expect(find.text('Updated'), findsOneWidget);
  });


  test('legacy values preserve positions without guessing cumulative GPA', () {
    final stats = DashboardStatsModel.fromJson({
      'pastTermGpas': [null, 16.4, -1, 22],
    });
    expect(stats.currentTerm, isNull);
    expect(stats.currentTermUnits, isNull);
    expect(stats.currentTermCoursesCount, isNull);
    expect(stats.passedUnits, isNull);
    expect(stats.totalGpa, isNull);
    expect(stats.terms.single, (label: 'ردیف 2', gpa: 16.4));
  });

  test('named semesters and explicit zero credits', () {
    final stats = DashboardStatsModel.fromJson({
      'passedUnits': 0, 'totalGpa': '17.25',
      'termGpas': [{'termCode': '14031', 'gpa': 18}, {'gpa': null}],
    });
    expect(stats.passedUnits, 0);
    expect(stats.totalGpa, 17.25);
    expect(stats.terms.single.label, '14031');
  });

  testWidgets('upcoming failure leaves stats visible', (tester) async {
    final api = FakeDashboard();
    await tester.pumpWidget(MaterialApp(home: DashboardScreen(service: api)));
    expect(find.byType(LinearProgressIndicator), findsWidgets);
    api.stats.complete(DashboardStatsModel.fromJson({
      'totalGpa': 18.35, 'currentTerm': 5,
      'currentTermUnits': 17, 'currentTermCoursesCount': 0,
    }));
    api.upcoming.completeError(Exception('404'));
    await tester.pumpAndSettle();
    expect(find.text('5'), findsOneWidget);
    expect(find.text('17'), findsOneWidget);
    expect(find.text('0'), findsOneWidget);
    expect(find.text('18.35'), findsOneWidget);
    expect(find.textContaining('دریافت تکالیف ممکن نشد'), findsOneWidget);
  });

  testWidgets('ERP error leaves upcoming tasks visible', (tester) async {
    final api = FakeDashboard();
    await tester.pumpWidget(MaterialApp(home: DashboardScreen(service: api)));
    api.stats.completeError(Exception('ERP'));
    api.upcoming.complete([Task(1, 'تمرین', DateTime(2099))]);
    await tester.pumpAndSettle();
    expect(find.textContaining('داده موجود نیست'), findsOneWidget);
    expect(find.text('تمرین'), findsOneWidget);
  });

  testWidgets('empty results show no fabricated average', (tester) async {
    final api = FakeDashboard();
    await tester.pumpWidget(MaterialApp(home: DashboardScreen(service: api)));
    api.stats.complete(const DashboardStatsModel());
    api.upcoming.complete([]);
    await tester.pumpAndSettle();
    expect(find.text('داده موجود نیست'), findsNWidgets(6));
    expect(find.text('تکلیف پیش‌رو ندارید.'), findsOneWidget);
  });
}
