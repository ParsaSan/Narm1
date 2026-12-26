import 'package:flutter/material.dart';
import 'package:flutter_test/flutter_test.dart';
import 'package:mobile/features/auth/state/auth_controller.dart';
import 'package:mobile/features/tasks/tasks.dart';
import 'package:mobile/features/tasks/tasks_screen.dart';

void main() {
  test('plain description preserves paragraphs and ignores active content', () {
    expect(
        readableDescription(
            '<p>A &amp; B</p><script>bad()</script><p>C<br>D</p>'),
        'A & B\nC\nD');
  });

  test('only unfinished tasks within 72 hours are near', () {
    final now = DateTime(2026);
    final task = Task(1, 'a', now.add(const Duration(days: 3)));
    expect(task.near(now), isTrue);
    expect(task.near(now.subtract(const Duration(seconds: 1))), isFalse);
    expect(task.changed(status: Stage.done).near(now), isFalse);
    expect(
        TaskFilter.pending.matches(task.changed(status: Stage.doing)), isTrue);
    expect(TaskFilter.manual.matches(task.changed(status: Stage.done)), isTrue);
  });

  for (final size in [const Size(390, 758), const Size(1440, 900)]) {
    testWidgets('filters and completion at $size', (tester) async {
      await tester.binding.setSurfaceSize(size);
      addTearDown(() => tester.binding.setSurfaceSize(null));
      authController.loginAsDemo();
      await tester.pumpWidget(const MaterialApp(home: TasksScreen()));
      await tester.pumpAndSettle();
      Future<void> tap(String label) async {
        await tester.tap(find.text(label).first);
        await tester.pumpAndSettle();
      }

      await tap('کار شخصی');
      expect(find.text('از LMS'), findsNothing);
      expect(find.text('مرور یادداشت‌ها'), findsOneWidget);
      await tap('همه');
      await tap(Stage.todo.label);
      await tap(Stage.doing.label);
      expect(find.text(Stage.doing.label), findsOneWidget);
      expect(find.text('عقب‌افتاده'), findsOneWidget);
      expect(find.text('از LMS'), findsOneWidget);
      await tap(Stage.doing.label);
      await tester.tap(find.text('انجام‌شده').last);
      await tester.pumpAndSettle();
      expect(find.text('عقب‌افتاده'), findsNothing);
      expect(find.text(Bucket.today.label), findsNothing);
      await tap('در انتظار');
      expect(find.text('از LMS'), findsNothing);
      await tap('انجام‌شده');
      expect(find.text('از LMS'), findsOneWidget);
      expect(find.text('مرور یادداشت‌ها'), findsNothing);
      await tester.pumpWidget(const SizedBox());
    });
  }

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
    await tester.tap(find.byTooltip('افزودن کار شخصی'));
    await tester.pumpAndSettle();
    await tester.tap(find.text('ذخیره'));
    await tester.pumpAndSettle();
    expect(find.text('عنوان را وارد کنید'), findsOneWidget);
    await tester.pumpWidget(const SizedBox());
  });
}
