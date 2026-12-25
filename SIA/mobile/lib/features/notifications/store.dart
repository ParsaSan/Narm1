import 'dart:async';

import 'package:flutter/foundation.dart';

import '../../core/network/api_client.dart';
import '../../core/network/auth_http_client.dart';

typedef Notice = ({int id, String title, String message, bool read});
typedef Reminders = ({bool day, bool hour});

abstract class InboxStore {
  Future<int> count();
  Future<List<Notice>> list();
  Future<void> mark(int? id);
  Future<Reminders> settings();
  Future<void> save(Reminders value);
  void close() {}
}

// Provisional JSON contract. Keep DTO keys isolated until backend approval.
class RemoteInbox extends InboxStore {
  RemoteInbox(this.client);
  final AuthHttpClient client;
  late final api = ApiClient(client: client);
  static const path = '/notifications';

  @override
  Future<int> count() async {
    final n = (await api.get('$path/unread-count'))['count'] as int;
    if (n < 0) throw const FormatException();
    return n;
  }

  @override
  Future<List<Notice>> list() async => [
    for (final item in await api.getList(path))
      (id: item['id'] as int, title: item['title'] as String,
       message: item['message'] as String, read: item['read'] as bool),
  ];

  @override
  Future<void> mark(int? id) async {
    if (id == null) {
      await api.post('$path/read-all', {});
    } else {
      await api.patch('$path/$id/read');
    }
  }

  @override
  Future<Reminders> settings() async {
    final data = await api.get('$path/settings');
    return (day: data['oneDayBefore'] as bool, hour: data['oneHourBefore'] as bool);
  }

  @override
  Future<void> save(Reminders value) async {
    await api.put('$path/settings', {
      'oneDayBefore': value.day, 'oneHourBefore': value.hour,
    });
  }

  @override
  void close() => client.close();
}

class SampleInbox extends InboxStore {
  Reminders value = (day: true, hour: true);
  final rows = <Notice>[
    (id: 1, title: 'تحویل تمرین', message: 'یک ساعت تا موعد باقی مانده است.', read: false),
    (id: 2, title: 'آزمون فردا', message: 'یک روز تا آزمون باقی مانده است.', read: false),
    (id: 3, title: 'خوش آمدید', message: 'اعلان‌های شما اینجا نمایش داده می‌شوند.', read: true),
  ];

  @override
  Future<int> count() async => rows.where((n) => !n.read).length;
  @override
  Future<List<Notice>> list() async => List.of(rows);
  @override
  Future<void> mark(int? id) async {
    for (var i = 0; i < rows.length; i++) {
      final n = rows[i];
      if (id == null || n.id == id) {
        rows[i] = (id: n.id, title: n.title, message: n.message, read: true);
      }
    }
  }

  @override
  Future<Reminders> settings() async => value;
  @override
  Future<void> save(Reminders next) async {
    value = next;
  }
}

class InboxCounter extends ChangeNotifier {
  InboxCounter(this.store) {
    refresh();
    timer = Timer.periodic(const Duration(seconds: 60), (_) => refresh());
  }

  final InboxStore store;
  late final Timer timer;
  int? unread;
  bool closed = false;
  bool pending = false;
  bool again = false;

  Future<void> refresh() async {
    if (closed) return;
    if (pending) {
      again = true;
      return;
    }
    pending = true;
    int? result;
    try {
      result = await store.count();
    } catch (_) {
      // Unknown count (including 404) must not become a fake zero.
      result = null;
    }
    pending = false;
    if (closed) return;
    if (again) {
      again = false;
      await refresh();
      return;
    }
    unread = result;
    notifyListeners();
  }

  @override
  void dispose() {
    closed = true;
    timer.cancel();
    store.close();
    super.dispose();
  }
}
