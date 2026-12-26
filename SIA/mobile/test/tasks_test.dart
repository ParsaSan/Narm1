import 'package:flutter/material.dart';
import 'package:flutter_test/flutter_test.dart';
import 'package:mobile/features/auth/state/auth_controller.dart';
import 'package:mobile/features/tasks/tasks.dart';
import 'package:mobile/features/tasks/tasks_screen.dart';

void main() {
  test('Saturday to Friday, overdue and completed', () {
    final now = DateTime(2026, 1, 3, 12);
    final lateTask = Task(1, 'a', DateTime(2026, 1, 2));
    expect(lateTask.overdue(now), isTrue);
    expect(lateTask.group(now), Bucket.today);
    expect(Task(2, 'b', DateTime(2026, 1, 3, 23)).group(now), Bucket.today);
    expect(Task(3, 'c', DateTime(2026, 1, 9)).group(now), Bucket.week);
    expect(Task(4, 'd', DateTime(2026, 1, 10)).group(now), Bucket.later);
    expect(lateTask.changed(status: Stage.done).group(now), Bucket.done);
  });

  test('personal create, edit, change status and delete', () async {
    final repo = DemoTasks();
    await repo.save(const Task(0, 'new', null));
    final task = (await repo.list()).last;
    await repo.save(Task(task.id, 'edited', DateTime(2030)));
    await repo.status(task, Stage.doing);
    final updated = (await repo.list()).last;
    expect(updated.title, 'edited');
    expect(updated.stage, Stage.doing);
    await repo.remove(updated);
    expect((await repo.list()).any((t) => t.id == task.id), isFalse);
  });

  test('LMS only permits status', () async {
    final repo = DemoTasks();
    final task = (await repo.list()).firstWhere((t) => t.lms);
    await expectLater(repo.save(task), throwsStateError);
    await expectLater(repo.remove(task), throwsStateError);
    await repo.status(task, Stage.done);
    expect((await repo.list()).first.stage, Stage.done);
  });

  testWidgets('demo shows label and validates empty title', (tester) async {
    authController.loginAsDemo();
    await tester.pumpWidget(const MaterialApp(home: TasksScreen()));
    await tester.pumpAndSettle();
    expect(find.text('تکالیف • نمونه'), findsOneWidget);
    expect(find.text('از LMS'), findsOneWidget);
    await tester.tap(find.text('کار شخصی'));
    await tester.pumpAndSettle();
    await tester.tap(find.text('ذخیره'));
    await tester.pumpAndSettle();
    expect(find.text('عنوان را وارد کنید'), findsOneWidget);
    await tester.pumpWidget(const SizedBox());
  });
}
