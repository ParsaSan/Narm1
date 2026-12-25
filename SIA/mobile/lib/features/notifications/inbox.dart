import 'package:flutter/material.dart';

import '../../core/network/auth_http_client.dart';
import '../../core/theme/app_colors.dart';
import '../auth/state/auth_controller.dart';
import 'store.dart';

Widget inboxBuilder(BuildContext context, Widget? child) =>
    _Session(child: child ?? const SizedBox.shrink());

class _Session extends StatefulWidget {
  const _Session({required this.child});
  final Widget child;
  @override
  State<_Session> createState() => _SessionState();
}

class _SessionState extends State<_Session> {
  Object? owner;
  InboxCounter? counter;

  @override
  void initState() {
    super.initState();
    authController.addListener(changed);
    bind();
  }

  void changed() => setState(bind);

  void bind() {
    final user = authController.user;
    if (identical(owner, user)) return;
    counter?.dispose();
    owner = user;
    counter = user == null ? null : InboxCounter(authController.isDemo
        ? SampleInbox()
        : RemoteInbox(AuthHttpClient(null,
            () => mounted && identical(authController.user, user))));
  }

  @override
  void dispose() {
    authController.removeListener(changed);
    counter?.dispose();
    super.dispose();
  }

  @override
  Widget build(BuildContext context) => _Scope(counter, child: widget.child);
}

class _Scope extends InheritedWidget {
  const _Scope(this.counter, {required super.child});
  final InboxCounter? counter;
  static InboxCounter? of(BuildContext context) =>
      context.dependOnInheritedWidgetOfExactType<_Scope>()?.counter;
  @override
  bool updateShouldNotify(_Scope oldWidget) => oldWidget.counter != counter;
}

class InboxPreview extends StatelessWidget {
  const InboxPreview({super.key});
  @override
  Widget build(BuildContext context) => Scaffold(
    appBar: AppBar(title: const Text('اعلان‌ها • نمونه'), actions: const [InboxBell()]),
    body: const Center(child: Text('برای مشاهدهٔ اعلان‌های آزمایشی زنگ را بزنید.')),
  );
}

class InboxBell extends StatelessWidget {
  const InboxBell({super.key});
  @override
  Widget build(BuildContext context) {
    final counter = _Scope.of(context);
    if (counter == null) return const SizedBox.shrink();
    return ListenableBuilder(listenable: counter, builder: (context, _) {
      final n = counter.unread;
      return IconButton(
        tooltip: 'اعلان‌ها',
        icon: Badge(
          isLabelVisible: n != null && n > 0,
          label: Text('${n ?? 0}'),
          child: const Icon(Icons.notifications_outlined),
        ),
        onPressed: () => Navigator.of(context).push(MaterialPageRoute<void>(
          builder: (context) => _Scope.of(context) == counter
              ? _Inbox(counter) : const SizedBox.shrink(),
        )),
      );
    });
  }
}

class _Inbox extends StatefulWidget {
  const _Inbox(this.counter);
  final InboxCounter counter;
  @override
  State<_Inbox> createState() => _InboxState();
}

class _InboxState extends State<_Inbox> {
  InboxStore get store => widget.counter.store;
  bool get active => mounted && !widget.counter.closed;
  List<Notice>? items;
  Reminders? reminders;
  bool busy = false;
  bool saving = false;
  String? error;
  String? settingsError;

  @override
  void initState() {
    super.initState();
    load();
    configure();
  }

  Future<void> load({bool mark = false, int? id}) async {
    if (!active || busy) return;
    setState(() {
      busy = true;
      error = null;
    });
    try {
      if (mark) {
        await store.mark(id);
        if (!active) return;
        widget.counter.refresh();
      }
      items = await store.list();
      if (active && !mark) widget.counter.refresh();
    } catch (_) {
      error = 'به‌روزرسانی اعلان‌ها ممکن نشد.';
    } finally {
      if (active) setState(() => busy = false);
    }
  }

  Future<void> configure([Reminders? next]) async {
    if (!active || saving) return;
    setState(() {
      saving = true;
      settingsError = null;
    });
    try {
      if (next == null) {
        reminders = await store.settings();
      } else {
        await store.save(next);
        reminders = next;
      }
    } catch (_) {
      settingsError = next == null ? 'تنظیمات دریافت نشد.' : 'ذخیرهٔ تنظیمات تأیید نشد.';
    } finally {
      if (active) setState(() => saving = false);
    }
  }

  @override
  Widget build(BuildContext context) {
    final r = reminders;
    final sample = store is SampleInbox;
    return Directionality(textDirection: TextDirection.rtl, child: Scaffold(
      backgroundColor: AppColors.background,
      appBar: AppBar(
        title: Text(sample ? 'اعلان‌ها • نمونه' : 'اعلان‌ها'),
        actions: [
          IconButton(tooltip: 'دریافت دوباره', icon: const Icon(Icons.refresh),
              onPressed: busy ? null : () => load()),
        ],
      ),
      body: Align(alignment: Alignment.topCenter, child: ConstrainedBox(
          constraints: const BoxConstraints(maxWidth: 760),
          child: ListView(padding: const EdgeInsets.all(12), children: [
        if (sample) const Text('داده‌های آزمایشی • تغییرات موقت هستند'),
        Card(color: AppColors.surface, child: ExpansionTile(
          initiallyExpanded: settingsError != null,
          leading: const Icon(Icons.alarm),
          title: const Text('یادآوری پیش از موعد'),
          children: [
            if (saving) const LinearProgressIndicator(),
            if (r != null) ...[
              SwitchListTile(title: const Text('یک روز قبل'), value: r.day,
                onChanged: saving ? null : (v) => configure((day: v, hour: r.hour))),
              SwitchListTile(title: const Text('یک ساعت قبل'), value: r.hour,
                onChanged: saving ? null : (v) => configure((day: r.day, hour: v))),
            ],
          ],
        )),
        if (settingsError != null)
          TextButton(onPressed: () => configure(), child: Text('$settingsError تلاش دوباره')),
        Align(alignment: AlignmentDirectional.centerEnd, child: TextButton(
          onPressed: busy || !(items?.any((n) => !n.read) ?? false)
              ? null : () => load(mark: true),
          child: const Text('خواندن همه'),
        )),
        if (busy) const LinearProgressIndicator(),
        if (error != null)
          TextButton(onPressed: () => load(), child: Text('$error تلاش دوباره')),
        if (!busy && error == null && items?.isEmpty == true)
          const Center(child: Text('اعلانی ندارید.')),
        for (final n in items ?? const <Notice>[])
          Card(color: n.read ? AppColors.surface : AppColors.tagBg,
            child: ListTile(
              leading: Icon(n.read ? Icons.drafts_outlined : Icons.mail_outline,
                color: n.read ? null : AppColors.primaryLight),
              title: Text(n.title, style: TextStyle(
                  fontWeight: n.read ? FontWeight.normal : FontWeight.bold)),
              subtitle: Text(n.message),
              trailing: Text(n.read ? 'خوانده‌شده' : 'خوانده‌نشده'),
              onTap: busy || n.read ? null : () => load(mark: true, id: n.id),
            )),
      ]))),
    ));
  }
}
