import 'dart:async';

import 'package:flutter/material.dart';
import 'package:shared_preferences/shared_preferences.dart';

import '../../core/theme/app_colors.dart';
import '../../core/config/api_config.dart';
import '../../core/network/api_client.dart';
import '../../core/network/api_exception.dart';
import '../../core/network/auth_http_client.dart';
import '../auth/state/auth_controller.dart';

enum SyncEntry { login }

class SyncHome extends StatefulWidget {
  const SyncHome({
    super.key,
    required this.freshLogin,
    required this.child,
    this.fetch,
  });

  final bool freshLogin;
  final Widget child;
  final Future<Map<String, dynamic>> Function()? fetch;

  @override
  State<SyncHome> createState() => _SyncHomeState();
}

class _SyncHomeState extends State<SyncHome> {
  final _user = authController.user;
  late final _http = AuthHttpClient(null, () => _active);
  late final _api = ApiClient(client: _http);
  Timer? _next;
  Timer? _deadline;
  bool _running = false;
  bool _blocking = false;
  bool _checking = false;
  bool _visible = false;
  bool _unavailable = false;
  int _errors = 0;
  int _samples = 0;
  Map<String, dynamic> _data = {};

  bool get _active =>
      mounted && _running && identical(_user, authController.user);

  @override
  void initState() {
    super.initState();
    final user = _user;
    // AuthResponse has no authSource. This version routes STUDENT via LMS.
    if (user == null || authController.isDemo || user.role != 'STUDENT') {
      return;
    }
    _running = true;
    _checking = widget.freshLogin && (user.id ?? 0) > 0;
    authController.addListener(_sessionChanged);
    _deadline = Timer(const Duration(seconds: 45), () => _finish(error: true));
    _start();
  }

  Future<void> _start() async {
    final id = _user?.id;
    if (id != null && id > 0) {
      // Device-local history only. A restored session proves a prior login.
      final key = 'sync.seen.${ApiConfig.baseUrl}.$id';
      try {
        final prefs = await SharedPreferences.getInstance();
        if (!_active) return;
        final seen = prefs.getBool(key) ?? false;
        _blocking = widget.freshLogin && !seen;
        if (!seen) unawaited(prefs.setBool(key, true).then<void>((_) {},
            onError: (Object _) {}));
      } catch (_) {
        // Storage failure must never prevent access to home.
        _blocking = false;
      }
    }
    if (!_active) return;
    setState(() {
      _checking = false;
      _visible = widget.freshLogin;
    });
    await _poll();
  }

  Future<void> _poll() async {
    try {
      final data = await (widget.fetch?.call() ?? _api.get('/sync/status'));
      if (!_active) return;
      final states = [data['lmsStatus'], data['erpStatus']];
      const valid = {'IDLE', 'IN_PROGRESS', 'SUCCESS', 'FAILED'};
      if (!states.every(valid.contains)) throw const FormatException();
      _errors = 0;
      _samples++;
      final busy = states.contains('IN_PROGRESS');
      if (!_visible && !busy) {
        _stop();
        return;
      }
      setState(() {
        _visible = true;
        _data = data;
        // A previous successful sync can survive a failed/in-flight refresh.
        for (final source in ['Lms', 'Erp']) {
          final stamp = data['last${source}Sync'];
          if (stamp != null && data['${source.toLowerCase()}Status'] != 'SUCCESS') {
            _blocking = false;
          }
        }
      });
      // Background workers start independently. Initial responses may be
      // IDLE or cached terminal results. The server exposes no run ID.
      if (!busy && !states.contains('IDLE') &&
          (!widget.freshLogin || _samples >= 4)) {
        _finish();
        return;
      }
      if (!busy && states.contains('IDLE') && _samples >= 7) {
        _finish(error: true);
        return;
      }
    } catch (error) {
      if (!_active) return;
      if ((error is ApiException && error.statusCode == null) ||
          ++_errors >= 3) {
        _finish(error: true);
        return;
      }
      setState(() => _blocking = false);
    }
    if (_active) _next = Timer(const Duration(seconds: 1), _poll);
  }

  void _sessionChanged() {
    if (!_active) {
      _stop();
      if (mounted) setState(() => _visible = _blocking = false);
    }
  }

  void _finish({bool error = false}) {
    if (!_active) return;
    _stop();
    setState(() {
      _blocking = false;
      _unavailable = error;
    });
  }

  void _stop() {
    authController.removeListener(_sessionChanged);
    _next?.cancel();
    _deadline?.cancel();
    _checking = false;
    if (_running) _http.close();
    _running = false;
  }

  @override
  void dispose() {
    _stop();
    super.dispose();
  }

  String _line(String source) {
    final key = source.toLowerCase();
    // Failure messages can contain raw upstream exceptions.
    final label = switch (_data['${key}Status']) {
      'SUCCESS' => 'به‌روز شد',
      'FAILED' => 'به‌روزرسانی انجام نشد',
      _ when _unavailable => 'نتیجه مشخص نیست',
      'IN_PROGRESS' => 'در حال دریافت',
      _ => 'در انتظار شروع',
    };
    return '$source — $label';
  }

  @override
  Widget build(BuildContext context) {
    if (_checking) return const Scaffold();
    final panel = Material(
      key: const ValueKey('sync-panel'),
      color: AppColors.surface,
      textStyle: Theme.of(context).textTheme.bodyMedium?.copyWith(color: AppColors.textPrimary),
      child: SafeArea(
        bottom: false,
        child: Padding(
          padding: const EdgeInsets.all(12),
          child: Column(mainAxisSize: MainAxisSize.min, children: [
            if (_running) const LinearProgressIndicator(),
            Text(_unavailable
                ? 'دریافت وضعیت کامل نشد'
                : _running ? 'در حال دریافت از LMS و ERP' : 'نتیجهٔ دریافت'),
            Text(_line('LMS')),
            Text(_line('ERP')),
            if (_unavailable || _data['lmsStatus'] == 'FAILED' ||
                _data['erpStatus'] == 'FAILED')
              const Text('در صورت وجود، اطلاعات قبلی در دسترس است.'),
            TextButton(
              onPressed: () {
                if (_blocking) {
                  setState(() => _blocking = false);
                } else {
                  _stop();
                  setState(() => _visible = false);
                }
              },
              style: TextButton.styleFrom(foregroundColor: AppColors.accent),
              child: Text(_blocking ? 'ادامه در پس‌زمینه' : 'بستن'),
            ),
          ]),
        ),
      ),
    );
    if (_blocking) {
      return Scaffold(
        backgroundColor: AppColors.background,
        body: Center(child: SizedBox(width: double.infinity,
            child: SingleChildScrollView(child: panel))),
      );
    }
    return ColoredBox(
      color: AppColors.background,
      child: Column(crossAxisAlignment: CrossAxisAlignment.stretch, children: [
      if (_visible)
        ConstrainedBox(
          constraints: BoxConstraints(maxHeight: MediaQuery.sizeOf(context).height * .4),
          child: SingleChildScrollView(child: panel),
        ),
      Expanded(child: widget.child),
    ]));
  }
}
