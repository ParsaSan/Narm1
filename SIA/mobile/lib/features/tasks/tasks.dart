import 'package:html/dom.dart' as dom;
import 'package:html/parser.dart' show parseFragment;

import '../../core/network/api_client.dart';

String readableDescription(String input) {
  final fragment = parseFragment(input);
  for (final node in fragment.querySelectorAll('script,style,template,iframe')) {
    node.remove();
  }
  for (final node in fragment.querySelectorAll('br,p,li,div,tr,h1,h2,h3')) {
    node.nodes.add(dom.Text('\n'));
  }
  return (fragment.text ?? '').replaceAll('\u00a0', ' ').trim();
}

enum TaskFilter {
  all('همه'), pending('در انتظار'), done('انجام‌شده'), manual('کار شخصی');
  const TaskFilter(this.label);
  final String label;

  bool matches(Task task) => switch (this) {
    all => true,
    pending => task.stage != Stage.done,
    done => task.stage == Stage.done,
    manual => !task.lms,
  };
}

enum Stage {
  todo('برای انجام'), doing('در حال انجام'), done('انجام‌شده');
  const Stage(this.label);
  final String label;
  String get wire => name.toUpperCase();
}

enum Bucket {
  today('امروز و عقب‌افتاده‌ها'), week('این هفته'),
  later('بعداً'), done('انجام‌شده');
  const Bucket(this.label);
  final String label;
}

class Task {
  const Task(this.id, this.title, this.due, {this.stage = Stage.todo,
    this.lms = false, this.course, this.courseId, this.description = '', this.type = 'PERSONAL'});

  final int id;
  final String title, description, type;
  final String? course;
  final int? courseId;
  final DateTime? due;
  final Stage stage;
  final bool lms;

  factory Task.fromJson(Map<String, dynamic> j) => Task(
    j['id'] as int, j['title'] as String,
    j['dueDate'] == null ? null : DateTime.parse(j['dueDate']).toLocal(),
    stage: Stage.values.firstWhere((s) => s.wire == j['status']),
    lms: switch (j['source']) {
      'LMS' => true, 'MANUAL' => false, _ => throw const FormatException(),
    },
    course: j['courseName'], courseId: j['courseId'],
    description: j['description'] ?? '',
    type: j['type'] ?? 'PERSONAL',
  );

  bool overdue(DateTime now) => stage != Stage.done && (due?.isBefore(now) ?? false);

  bool near(DateTime now) => stage != Stage.done && due != null &&
      !overdue(now) && due!.difference(now) <= const Duration(days: 3);

  Bucket group(DateTime now) {
    if (stage == Stage.done) return Bucket.done;
    final d = due;
    if (d == null) return Bucket.later;
    if (d.isBefore(DateTime(now.year, now.month, now.day + 1))) return Bucket.today;
    final saturday = DateTime(now.year, now.month, now.day + 7 - (now.weekday + 1) % 7);
    return d.isBefore(saturday) ? Bucket.week : Bucket.later;
  }

  Task changed({int? newId, Stage? status}) => Task(newId ?? id, title, due,
    stage: status ?? stage, lms: lms, course: course, courseId: courseId,
    description: description, type: type);

  void requireManual() {
    if (lms) throw StateError('LMS tasks allow status changes only');
  }
}

abstract class TaskRepository {
  Future<List<Task>> list({bool upcoming = false});
  Future<void> save(Task task);
  Future<void> remove(Task task);
  Future<void> status(Task task, Stage stage);
  Future<void> sync();
}

class ApiTasks implements TaskRepository {
  ApiTasks(this.api, this.active);
  final ApiClient api;
  final bool Function() active;

  @override
  Future<List<Task>> list({bool upcoming = false}) async =>
      (await api.getList(upcoming ? '/tasks/upcoming' : '/tasks'))
          .map((item) => Task.fromJson(item as Map<String, dynamic>)).toList();

  @override
  Future<void> save(Task task) async {
    task.requireManual();
    final body = <String, dynamic>{
      'title': task.title, 'description': task.description,
      'dueDate': task.due?.toLocal().toIso8601String(), 'type': task.type,
      'courseId': task.courseId,
    };
    if (task.id == 0) {
      await api.post('/tasks', body);
    } else {
      await api.put('/tasks/${task.id}', body);
    }
  }

  @override
  Future<void> remove(Task task) async {
    task.requireManual();
    await api.delete('/tasks/${task.id}');
  }

  @override
  Future<void> status(Task task, Stage stage) async {
    await api.patch('/tasks/${task.id}/status', {'status': stage.wire});
  }

  @override
  Future<void> sync() async {
    await api.post('/sync/lms', {});
    for (var i = 0; i < 30; i++) {
      await Future<void>.delayed(const Duration(seconds: 1));
      if (!active()) return;
      final state = (await api.get('/sync/status'))['lmsStatus'];
      if (i < 2) continue;
      if (state == 'SUCCESS') return;
      if (state == 'FAILED') break;
    }
    throw StateError('LMS sync unconfirmed');
  }
}

class DemoTasks implements TaskRepository {
  int _next = 3;
  final _items = [
    Task(1, 'تحویل تمرین', DateTime.now().subtract(const Duration(hours: 2)),
        lms: true, course: 'مهندسی نرم‌افزار', type: 'ASSIGNMENT'),
    const Task(2, 'مرور یادداشت‌ها', null),
  ];

  @override
  Future<List<Task>> list({bool upcoming = false}) async => _items.where((t) =>
      !upcoming || (t.stage != Stage.done && (t.due?.isAfter(DateTime.now()) ?? false))).toList();

  int _index(Task task) => _items.indexWhere((t) => t.id == task.id);

  @override
  Future<void> save(Task task) async {
    task.requireManual();
    if (task.id == 0) {
      _items.add(task.changed(newId: _next++));
    } else {
      _items[_index(task)].requireManual();
      _items[_index(task)] = task;
    }
  }

  @override
  Future<void> remove(Task task) async {
    _items[_index(task)].requireManual();
    _items.removeAt(_index(task));
  }

  @override
  Future<void> status(Task task, Stage stage) async {
    final i = _index(task);
    _items[i] = _items[i].changed(status: stage);
  }

  @override
  Future<void> sync() => Future<void>.delayed(const Duration(milliseconds: 300));
}
