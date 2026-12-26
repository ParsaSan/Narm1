import 'dart:async';

import 'package:flutter/material.dart';

import '../../core/network/api_client.dart';
import '../../core/network/auth_http_client.dart';
import '../../core/theme/app_colors.dart';
import '../auth/state/auth_controller.dart';
import 'tasks.dart';

class TasksScreen extends StatelessWidget {
  const TasksScreen({super.key});

  @override
  Widget build(BuildContext context) => ListenableBuilder(
    listenable: authController,
    builder: (_, child) => authController.isLoggedIn
        ? _Board(key: ObjectKey(authController.user))
        : const SizedBox.shrink(),
  );
}

class _Board extends StatefulWidget {
  const _Board({super.key});
  @override
  State<_Board> createState() => _BoardState();
}

class _BoardState extends State<_Board> {
  final owner = authController.user;
  final demo = authController.isDemo;
  bool get active => mounted && identical(owner, authController.user);
  late final client = AuthHttpClient(null, () => active);
  late final TaskRepository repo = demo
      ? DemoTasks() : ApiTasks(ApiClient(client: client), () => active);
  late final Timer clock;
  List<Task> items = [];
  bool busy = false;
  String? error;

  @override
  void initState() {
    super.initState();
    clock = Timer.periodic(const Duration(minutes: 1), (_) => setState(() {}));
    run();
  }

  @override
  void dispose() {
    clock.cancel();
    if (!demo) client.close();
    super.dispose();
  }

  Future<void> run([Future<void> Function()? action, bool sync = false]) async {
    if (!active || busy) return;
    setState(() {
      busy = true;
      error = null;
    });
    var reading = action == null;
    try {
      if (action != null) await action();
      if (!active) return;
      reading = true;
      final result = await repo.list();
      if (!active) return;
      items = result..sort((a, b) => (a.due ?? DateTime(9999))
          .compareTo(b.due ?? DateTime(9999)));
      if (sync && mounted) {
        ScaffoldMessenger.of(context).showSnackBar(SnackBar(
          content: Text(demo ? 'همگام‌سازی شبیه‌سازی شد' : 'تکالیف به‌روز شدند')));
      }
    } catch (_) {
      if (active) {
        error = reading ? 'فهرست به‌روز نشد. دوباره دریافت کنید.'
            : sync ? 'همگام‌سازی LMS تأیید نشد.' : 'تغییر تأیید نشد. فهرست را بررسی کنید.';
      }
    } finally {
      if (active) setState(() => busy = false);
    }
  }

  Future<void> edit([Task? task]) async {
    if (task?.lms == true) return;
    final value = await showDialog<Task>(
      context: context, builder: (_) => _Editor(task));
    if (active && value != null) await run(() => repo.save(value));
  }

  Future<void> remove(Task task) async {
    final ok = await showDialog<bool>(context: context, builder: (c) =>
      AlertDialog(title: Text('«${task.title}» حذف شود؟'), actions: [
        TextButton(onPressed: () => Navigator.pop(c), child: const Text('لغو')),
        TextButton(onPressed: () => Navigator.pop(c, true), child: const Text('حذف')),
      ]));
    if (active && ok == true) await run(() => repo.remove(task));
  }

  Widget card(Task task, DateTime now) => Card(
    color: AppColors.surface,
    child: Padding(padding: const EdgeInsets.all(12), child: Column(
      crossAxisAlignment: CrossAxisAlignment.start, children: [
        Text(task.title, style: Theme.of(context).textTheme.titleMedium),
        if (task.lms) const Chip(label: Text('از LMS')),
        if (task.course != null) Text(task.course!),
        if (task.description.isNotEmpty) Text(task.description),
        Text(task.due == null ? 'بدون موعد' : 'موعد ${dateLabel(task.due!)}'),
        if (task.overdue(now))
          const Text('عقب‌افتاده', style: TextStyle(color: Colors.orangeAccent)),
        Wrap(crossAxisAlignment: WrapCrossAlignment.center, children: [
          DropdownButton<Stage>(
            value: task.stage,
            items: [for (final s in Stage.values)
              DropdownMenuItem(value: s, child: Text(s.label))],
            onChanged: busy ? null : (s) {
              if (s != null) run(() => repo.status(task, s));
            },
          ),
          if (!task.lms) ...[
            IconButton(tooltip: 'ویرایش', onPressed: busy ? null : () => edit(task),
                icon: const Icon(Icons.edit_outlined)),
            IconButton(tooltip: 'حذف', onPressed: busy ? null : () => remove(task),
                icon: const Icon(Icons.delete_outline)),
          ],
        ]),
      ],
    )),
  );

  @override
  Widget build(BuildContext context) {
    final now = DateTime.now();
    return Directionality(textDirection: TextDirection.rtl, child: Scaffold(
      backgroundColor: AppColors.background,
      appBar: AppBar(title: Text(demo ? 'تکالیف • نمونه' : 'تکالیف'), actions: [
        IconButton(tooltip: 'دریافت دوباره', onPressed: busy ? null : () => run(),
            icon: const Icon(Icons.refresh)),
      ]),
      body: Align(alignment: Alignment.topCenter, child: ConstrainedBox(
          constraints: const BoxConstraints(maxWidth: 760),
          child: ListView(padding: const EdgeInsets.all(16), children: [
        if (demo) const Text('داده‌های آزمایشی • تغییرات موقت هستند'),
        Wrap(spacing: 8, children: [
          FilledButton.icon(onPressed: busy ? null : () => edit(),
              icon: const Icon(Icons.add), label: const Text('کار شخصی')),
          TextButton(onPressed: busy ? null : () => run(repo.sync, true),
              child: const Text('همگام‌سازی LMS')),
        ]),
        if (busy) const LinearProgressIndicator(),
        if (error != null) Text(error!),
        if (!busy && error == null && items.isEmpty) const Text('کاری ثبت نشده است.'),
        for (final group in Bucket.values)
          if (items.any((t) => t.group(now) == group)) ...[
            Padding(padding: const EdgeInsets.symmetric(vertical: 10),
              child: Text(group.label, style: const TextStyle(
                  color: AppColors.primaryLight, fontWeight: FontWeight.bold))),
            for (final task in items.where((t) => t.group(now) == group))
              card(task, now),
          ],
      ]))),
    ));
  }
}

String dateLabel(DateTime d) => d.toString().substring(0, 16);

class _Editor extends StatefulWidget {
  const _Editor(this.task);
  final Task? task;
  @override
  State<_Editor> createState() => _EditorState();
}

class _EditorState extends State<_Editor> {
  final form = GlobalKey<FormState>();
  late String title = widget.task?.title ?? '';
  late String notes = widget.task?.description ?? '';
  late DateTime? due = widget.task?.due;

  Future<void> pick() async {
    final initial = due ?? DateTime.now();
    final day = await showDatePicker(context: context, initialDate: initial,
        firstDate: DateTime(1), lastDate: DateTime(9999, 12, 31));
    if (!mounted || day == null) return;
    final time = await showTimePicker(context: context,
        initialTime: TimeOfDay.fromDateTime(initial));
    if (mounted && time != null) {
      setState(() => due = DateTime(day.year, day.month, day.day, time.hour, time.minute));
    }
  }

  @override
  Widget build(BuildContext context) {
    final old = widget.task;
    return AlertDialog(
      scrollable: true,
      title: Text(old == null ? 'کار شخصی جدید' : 'ویرایش کار'),
      content: Form(key: form, child: Column(mainAxisSize: MainAxisSize.min, children: [
        TextFormField(initialValue: title, maxLength: 255,
          decoration: const InputDecoration(labelText: 'عنوان'),
          validator: (s) => (s ?? '').trim().isEmpty ? 'عنوان را وارد کنید' : null,
          onChanged: (s) => title = s),
        TextFormField(initialValue: notes, maxLines: 3,
          decoration: const InputDecoration(labelText: 'توضیحات'),
          onChanged: (s) => notes = s),
        TextButton(onPressed: pick, child: Text(due == null ? 'انتخاب موعد' : dateLabel(due!))),
        if (due != null) TextButton(onPressed: () => setState(() => due = null),
            child: const Text('حذف موعد')),
      ])),
      actions: [
        TextButton(onPressed: () => Navigator.pop(context), child: const Text('لغو')),
        FilledButton(onPressed: () {
          if (!form.currentState!.validate()) return;
          Navigator.pop(context, Task(old?.id ?? 0, title.trim(), due,
              description: notes.trim(), stage: old?.stage ?? Stage.todo,
              type: old?.type ?? 'PERSONAL', course: old?.course,
              courseId: old?.courseId));
        }, child: const Text('ذخیره')),
      ],
    );
  }
}
