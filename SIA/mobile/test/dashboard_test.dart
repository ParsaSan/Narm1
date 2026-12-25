import 'dart:async';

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
