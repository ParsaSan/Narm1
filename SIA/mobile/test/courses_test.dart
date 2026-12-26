import 'package:flutter/material.dart';
import 'package:flutter_test/flutter_test.dart';
import 'package:mobile/core/network/api_client.dart';
import 'package:mobile/features/auth/state/auth_controller.dart';
import 'package:mobile/features/course/data/course_model.dart';
import 'package:mobile/features/course/presentation/course_list_screen.dart';
import 'package:mobile/features/course/presentation/erp_button.dart';
import 'package:mobile/features/course/presentation/widgets/course_card.dart';

void main() {
  test('participation uses academic status and respects denial', () {
    for (final status in ['CURRENT', 'PASSED', 'FAILED']) {
      final row = {'academicStatus': status, 'accessible': true};
      expect(Course.fromJson(row).canContribute, isTrue);
      expect(Course.fromJson({...row, 'accessible': false}).canContribute, isFalse);
    }
    for (final status in ['UNKNOWN', 'NONE', 'unexpected', null]) {
      final course = Course.fromJson({'academicStatus': status, 'enrolled': true});
      expect(course.canContribute, isFalse);
      expect(course.accessStatus, isNot(AccessStatus.passed));
    }
    expect(Course.fromJson({'enrolled': false}).accessStatus, AccessStatus.none);
  });

  test('list DTO preserves instructor, group and virtual schedule', () {
    final c = Course.fromJson({'groupNo': '03', 'instructor': 'الف',
      'deliveryMode': 'مجازی', 'units': 2});
    expect(c.groupNo, '03');
    expect(c.instructor, 'الف');
    expect(c.units, 2);
    expect(c.program, contains('مجازی'));
  });

  testWidgets('failed card with missing values', (tester) async {
    await tester.pumpWidget(MaterialApp(home: Scaffold(body: CourseCard(
      course: Course.fromJson({'academicStatus': 'FAILED'}), onTap: () {},
    ))));
    expect(find.text('مردود'), findsOneWidget);
    expect(find.text('برنامه ثبت نشده'), findsOneWidget);
    expect(find.textContaining('واحد نامشخص'), findsOneWidget);
  });

  testWidgets('empty ERP prompt rejects submission locally', (tester) async {
    await tester.pumpWidget(MaterialApp(home: Scaffold(body: ErpPrompt(
      api: ApiClient(), active: () => true,
    ))));
    final field = tester.widget<TextField>(find.byType(TextField));
    expect(field.obscureText, isTrue);
    expect(field.controller!.text, isEmpty);
    await tester.tap(find.text('ارسال'));
    await tester.pumpAndSettle();
    expect(find.text('رمز را وارد کنید'), findsOneWidget);
    await tester.pumpWidget(const SizedBox());
  });

  testWidgets('demo course list never asks for credentials', (tester) async {
    authController.loginAsDemo();
    await tester.pumpWidget(const MaterialApp(home: CourseListScreen()));
    await tester.pumpAndSettle();
    await tester.tap(find.text('به‌روزرسانی ERP'));
    // The busy spinner keeps scheduling frames until the dialog closes.
    await tester.pump();
    await tester.pump(const Duration(milliseconds: 350));
    expect(find.text('شبیه‌سازی آزمایشی ERP'), findsOneWidget);
    expect(find.byType(ErpPrompt), findsNothing);
    expect(find.text('رمز ERP'), findsNothing);
    await tester.tap(find.text('شبیه‌سازی'));
    await tester.pumpAndSettle();
    expect(find.text('شبیه‌سازی انجام شد.'), findsOneWidget);
    await tester.pumpWidget(const SizedBox());
  });
}
