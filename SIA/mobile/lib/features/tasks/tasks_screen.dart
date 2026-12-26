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
  late final TaskRepository repo =
      demo ? DemoTasks() : ApiTasks(ApiClient(client: client), () => active);
  late final Timer clock;
  List<Task> items = [];
  TaskFilter filter = TaskFilter.all;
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
      items = result
        ..sort((a, b) =>
            (a.due ?? DateTime(9999)).compareTo(b.due ?? DateTime(9999)));
      if (sync && mounted) {
        ScaffoldMessenger.of(context).showSnackBar(SnackBar(
            content:
                Text(demo ? 'همگام‌سازی شبیه‌سازی شد' : 'تکالیف به‌روز شدند')));
      }
    } catch (_) {
      if (active) {
        error = reading
            ? 'فهرست به‌روز نشد. دوباره دریافت کنید.'
            : sync
                ? 'همگام‌سازی LMS تأیید نشد.'
                : 'تغییر تأیید نشد. فهرست را بررسی کنید.';
      }
    } finally {
      if (active) setState(() => busy = false);
    }
  }

  Future<void> edit([Task? task]) async {
    if (task?.lms == true) return;
    final value =
        await showDialog<Task>(context: context, builder: (_) => _Editor(task));
    if (active && value != null) await run(() => repo.save(value));
  }

  Future<void> remove(Task task) async {
    final ok = await showDialog<bool>(
        context: context,
        builder: (c) =>
            AlertDialog(title: Text('«${task.title}» حذف شود؟'), actions: [
              TextButton(
                  onPressed: () => Navigator.pop(c), child: const Text('لغو')),
              TextButton(
                  onPressed: () => Navigator.pop(c, true),
                  child: const Text('حذف')),
            ]));
    if (active && ok == true) await run(() => repo.remove(task));
  }

  Widget pill(String text, Color color) => Container(
        padding: const EdgeInsets.symmetric(horizontal: 12, vertical: 6),
        decoration: BoxDecoration(
            color: color, borderRadius: BorderRadius.circular(24)),
        child: Text(text,
            style: const TextStyle(color: Colors.white, fontSize: 12)),
      );

  Widget card(Task task, DateTime now) {
    final (label, color) = task.overdue(now)
        ? ('عقب‌افتاده', const Color(0xffa02e46))
        : task.near(now)
            ? ('نزدیک', const Color(0xffa35055))
            : ('در انتظار', AppColors.tagBg);
    final progressColor = switch (task.stage) {
      Stage.todo => AppColors.primaryDeep,
      Stage.doing => AppColors.primary,
      Stage.done => const Color(0xff13745d),
    };
    final notes = readableDescription(task.description);
    return Card(
      margin: const EdgeInsets.only(bottom: 12),
      color: AppColors.surface,
      shape: RoundedRectangleBorder(
          borderRadius: BorderRadius.circular(16),
          side: const BorderSide(color: AppColors.outline)),
      child: Padding(
          padding: const EdgeInsets.all(14),
          child: Row(
            crossAxisAlignment: CrossAxisAlignment.start,
            children: [
              Expanded(
                  child: Column(
                      crossAxisAlignment: CrossAxisAlignment.start,
                      children: [
                    Text(task.title,
                        style: const TextStyle(
                            color: AppColors.textPrimary,
                            fontWeight: FontWeight.bold,
                            fontSize: 16)),
                    const SizedBox(height: 6),
                    if (task.course != null)
                      Text(task.course!,
                          style:
                              const TextStyle(color: AppColors.textSecondary)),
                    if (notes.isNotEmpty)
                      Text(notes,
                          style:
                              const TextStyle(color: AppColors.textSecondary)),
                    const SizedBox(height: 8),
                    Wrap(
                        spacing: 5,
                        crossAxisAlignment: WrapCrossAlignment.center,
                        children: [
                          const Icon(Icons.schedule,
                              size: 15, color: AppColors.accent),
                          Text(
                              task.due == null
                                  ? 'بدون موعد'
                                  : dateLabel(task.due!),
                              textDirection: TextDirection.ltr,
                              style: const TextStyle(
                                  color: AppColors.accent, fontSize: 12)),
                        ]),
                  ])),
              const SizedBox(width: 8),
              Column(children: [
                if (task.stage != Stage.done && task.due != null) ...[
                  pill(label, color),
                  const SizedBox(height: 8),
                ],
                PopupMenuButton<Stage>(
                  enabled: !busy,
                  tooltip: 'تغییر وضعیت • ${task.stage.label}',
                  initialValue: task.stage,
                  onSelected: (s) => run(() => repo.status(task, s)),
                  itemBuilder: (_) => [
                    for (final s in Stage.values)
                      PopupMenuItem(value: s, child: Text(s.label))
                  ],
                  child: pill(task.stage.label, progressColor),
                ),
                if (task.lms) ...[
                  const SizedBox(height: 8),
                  pill('از LMS', AppColors.badgeBg),
                ] else
                  Row(mainAxisSize: MainAxisSize.min, children: [
                    IconButton(
                        tooltip: 'ویرایش',
                        onPressed: busy ? null : () => edit(task),
                        icon: const Icon(Icons.edit_outlined, size: 18)),
                    IconButton(
                        tooltip: 'حذف',
                        onPressed: busy ? null : () => remove(task),
                        icon: const Icon(Icons.delete_outline, size: 18)),
                  ]),
              ]),
            ],
          )),
    );
  }

  @override
  Widget build(BuildContext context) {
    final now = DateTime.now();
    final visible = items.where(filter.matches).toList();
    final nearCount = visible.where((t) => t.near(now)).length;
    return Directionality(
        textDirection: TextDirection.rtl,
        child: Scaffold(
          backgroundColor: AppColors.background,
          floatingActionButton: FloatingActionButton(
              backgroundColor: AppColors.primary,
              foregroundColor: Colors.white,
              shape: const CircleBorder(),
              tooltip: 'افزودن کار شخصی',
              onPressed: busy ? null : () => edit(),
              child: const Icon(Icons.add)),
          appBar: AppBar(
              title: Text(demo ? 'تکالیف • نمونه' : 'فهرست کارها'),
              actions: [
                IconButton(
                    tooltip: 'همگام‌سازی LMS',
                    onPressed: busy ? null : () => run(repo.sync, true),
                    icon: const Icon(Icons.sync)),
                IconButton(
                    tooltip: 'دریافت دوباره',
                    onPressed: busy ? null : () => run(),
                    icon: const Icon(Icons.refresh)),
              ]),
          body: Align(
              alignment: Alignment.topCenter,
              child: ConstrainedBox(
                  constraints: const BoxConstraints(maxWidth: 760),
                  child: ListView(padding: const EdgeInsets.all(16), children: [
                    if (demo)
                      const Text('داده‌های آزمایشی • تغییرات موقت هستند'),
                    Wrap(
                        spacing: 6,
                        alignment: WrapAlignment.center,
                        children: [
                          for (final f in TaskFilter.values)
                            TextButton(
                                style: TextButton.styleFrom(
                                    backgroundColor: filter == f
                                        ? AppColors.primary
                                        : AppColors.tagBg,
                                    foregroundColor: Colors.white,
                                    padding: const EdgeInsets.symmetric(
                                        horizontal: 10),
                                    textStyle: const TextStyle(
                                        fontFamily: 'Vazirmatn', fontSize: 12)),
                                onPressed: () => setState(() => filter = f),
                                child: Text(f.label)),
                        ]),
                    if (busy) const LinearProgressIndicator(),
                    if (error != null) Text(error!),
                    if (nearCount > 0)
                      Card(
                          color: AppColors.surface,
                          margin: const EdgeInsets.symmetric(vertical: 12),
                          child: ListTile(
                              title: const Text('مهلت‌های نزدیک'),
                              subtitle: Text('$nearCount کار در ۳ روز آینده'))),
                    const SizedBox(height: 8),
                    if (!busy && error == null && visible.isEmpty)
                      const Text('کاری برای نمایش نیست.'),
                    for (final group in Bucket.values)
                      if (visible.any((t) => t.group(now) == group)) ...[
                        if (filter != TaskFilter.done)
                          Padding(
                              padding: const EdgeInsets.only(bottom: 8),
                              child: Text(group.label,
                                  style: const TextStyle(
                                      color: AppColors.primaryLight,
                                      fontWeight: FontWeight.bold))),
                        for (final task
                            in visible.where((t) => t.group(now) == group))
                          card(task, now),
                      ],
                    const SizedBox(height: 80),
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
    final day = await showDatePicker(
        context: context,
        initialDate: initial,
        firstDate: DateTime(1),
        lastDate: DateTime(9999, 12, 31));
    if (!mounted || day == null) return;
    final time = await showTimePicker(
        context: context, initialTime: TimeOfDay.fromDateTime(initial));
    if (mounted && time != null) {
      setState(() =>
          due = DateTime(day.year, day.month, day.day, time.hour, time.minute));
    }
  }

  @override
  Widget build(BuildContext context) {
    final old = widget.task;
    return AlertDialog(
      scrollable: true,
      title: Text(old == null ? 'کار شخصی جدید' : 'ویرایش کار'),
      content: Form(
          key: form,
          child: Column(mainAxisSize: MainAxisSize.min, children: [
            TextFormField(
                initialValue: title,
                maxLength: 255,
                decoration: const InputDecoration(labelText: 'عنوان'),
                validator: (s) =>
                    (s ?? '').trim().isEmpty ? 'عنوان را وارد کنید' : null,
                onChanged: (s) => title = s),
            TextFormField(
                initialValue: notes,
                maxLines: 3,
                decoration: const InputDecoration(labelText: 'توضیحات'),
                onChanged: (s) => notes = s),
            TextButton(
                onPressed: pick,
                child: Text(due == null ? 'انتخاب موعد' : dateLabel(due!))),
            if (due != null)
              TextButton(
                  onPressed: () => setState(() => due = null),
                  child: const Text('حذف موعد')),
          ])),
      actions: [
        TextButton(
            onPressed: () => Navigator.pop(context), child: const Text('لغو')),
        FilledButton(
            onPressed: () {
              if (!form.currentState!.validate()) return;
              Navigator.pop(
                  context,
                  Task(old?.id ?? 0, title.trim(), due,
                      description: notes.trim(),
                      stage: old?.stage ?? Stage.todo,
                      type: old?.type ?? 'PERSONAL',
                      course: old?.course,
                      courseId: old?.courseId));
            },
            child: const Text('ذخیره')),
      ],
    );
  }
}
