import 'package:flutter/material.dart';

import '../../../core/network/api_client.dart';
import '../../../core/network/auth_http_client.dart';
import '../../../core/theme/app_colors.dart';
import '../../auth/state/auth_controller.dart';

class ErpButton extends StatefulWidget {
  const ErpButton({super.key, required this.onSuccess});
  final Future<void> Function() onSuccess;

  @override
  State<ErpButton> createState() => _ErpButtonState();
}

class _ErpButtonState extends State<ErpButton> {
  final owner = authController.user;
  bool busy = false;
  AuthHttpClient? client;
  bool get active => mounted && owner != null && identical(owner, authController.user);

  @override
  void initState() {
    super.initState();
    authController.addListener(stopIfLoggedOut);
  }

  void stopIfLoggedOut() {
    if (!active) {
      client?.close();
      client = null;
    }
  }

  @override
  void dispose() {
    authController.removeListener(stopIfLoggedOut);
    client?.close();
    super.dispose();
  }

  Future<void> update() async {
    if (!active || busy) return;
    setState(() => busy = true);
    final demo = authController.isDemo;
    try {
      if (demo) {
        final ok = await showDialog<bool>(context: context, builder: (c) =>
          AlertDialog(title: const Text('شبیه‌سازی آزمایشی ERP'),
            actions: [
              TextButton(onPressed: () => Navigator.pop(c), child: const Text('لغو')),
              FilledButton(onPressed: () => Navigator.pop(c, true), child: const Text('شبیه‌سازی')),
            ]));
        if (ok != true || !active) return;
      } else {
        client = AuthHttpClient(null, () => active && busy);
        final api = ApiClient(client: client);
        final before = await api.get('/sync/status');
        if (!active) return;
        if (before['erpStatus'] == 'IN_PROGRESS') {
          message('به‌روزرسانی ERP از قبل در جریان است.');
          return;
        }
        final sent = await showDialog<bool>(context: context,
          builder: (_) => ErpPrompt(api: api, active: () => active));
        if (!active || sent == null) return;
        if (!sent) {
          message('ارسال درخواست ERP انجام نشد.');
          return;
        }
        final confirmed = await poll(api, before).timeout(
            const Duration(seconds: 45), onTimeout: () => false);
        if (!active) return;
        if (!confirmed) {
          message('نتیجهٔ ERP تأیید نشد. بعداً فهرست را تازه کنید.');
          return;
        }
      }
      if (!active) return;
      await widget.onSuccess();
      if (active) message(demo ? 'شبیه‌سازی انجام شد.' : 'ERP به‌روز شد.');
    } catch (_) {
      if (active) message('به‌روزرسانی ERP انجام نشد. داده‌های قبلی حفظ شدند.');
    } finally {
      client?.close();
      client = null;
      if (mounted) setState(() => busy = false);
    }
  }

  Future<bool> poll(ApiClient api, Map<String, dynamic> before) async {
    final session = client;
    var started = false;
    while (active && identical(client, session)) {
      await Future<void>.delayed(const Duration(seconds: 1));
      if (!active || !identical(client, session)) return false;
      final data = await api.get('/sync/status');
      final state = data['erpStatus'];
      if (state == 'IN_PROGRESS') started = true;
      // Cached terminal states may belong to the previous request.
      if (!started && state == before['erpStatus'] &&
          data['lastErpSync'] == before['lastErpSync']) continue;
      if (state == 'SUCCESS') return true;
      if (state == 'FAILED') throw StateError('ERP failed');
    }
    return false;
  }

  void message(String text) =>
      ScaffoldMessenger.of(context).showSnackBar(SnackBar(content: Text(text)));

  @override
  Widget build(BuildContext context) => TextButton.icon(
    onPressed: busy || !active ? null : update,
    icon: busy ? const SizedBox.square(dimension: 16,
        child: CircularProgressIndicator(strokeWidth: 2))
        : const Icon(Icons.sync, color: AppColors.primaryLight),
    label: Text(busy ? 'در حال پیگیری ERP' : 'به‌روزرسانی ERP'),
  );
}

class ErpPrompt extends StatefulWidget {
  const ErpPrompt({super.key, required this.api, required this.active});
  final ApiClient api;
  final bool Function() active;
  @override
  State<ErpPrompt> createState() => _ErpPromptState();
}

class _ErpPromptState extends State<ErpPrompt> {
  final input = TextEditingController();
  bool sending = false;
  bool invalid = false;

  @override
  void initState() {
    super.initState();
    authController.addListener(clearIfExpired);
  }

  void clearIfExpired() {
    if (!widget.active()) input.clear();
  }

  @override
  void dispose() {
    authController.removeListener(clearIfExpired);
    input.clear();
    input.dispose();
    super.dispose();
  }

  Future<void> submit() async {
    if (sending || !widget.active()) return;
    if (input.text.trim().isEmpty) {
      setState(() => invalid = true);
      return;
    }
    setState(() => sending = true);
    var ok = false;
    try {
      final pending = widget.api.post('/sync/erp', {'password': input.text});
      if (mounted) input.clear();
      await pending;
      ok = true;
    } catch (_) {
      if (mounted) input.clear();
    }
    if (mounted && ModalRoute.of(context)?.isCurrent == true) {
      Navigator.pop(context, ok);
    }
  }

  @override
  Widget build(BuildContext context) => PopScope(
    canPop: !sending,
    child: AlertDialog(
      title: const Text('به‌روزرسانی ERP'),
      content: TextField(
        controller: input, obscureText: true, enableSuggestions: false,
        autocorrect: false, autofillHints: null, enabled: !sending,
        enableIMEPersonalizedLearning: false,
        decoration: InputDecoration(labelText: 'رمز ERP',
          errorText: invalid ? 'رمز را وارد کنید' : null),
      ),
      actions: [
        TextButton(onPressed: sending ? null : () => Navigator.pop(context),
            child: const Text('لغو')),
        FilledButton(onPressed: sending ? null : submit, child: const Text('ارسال')),
      ],
    ),
  );
}
