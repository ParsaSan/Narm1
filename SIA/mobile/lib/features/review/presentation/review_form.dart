import 'package:flutter/material.dart';

import '../../../core/network/api_exception.dart';
import '../../auth/state/auth_controller.dart';
import '../data/review_models.dart';
import '../data/review_repository.dart';

/// Bottom sheet ثبت یا ویرایش نظر.
/// اگر نظر ثبت یا حذف شود، `true` برمی‌گرداند تا لیست دوباره لود شود.
Future<bool?> showReviewForm(
  BuildContext context, {
  required ReviewRepository repository,
  required int courseId,
  ReviewItem? existing,
  String? myNickname,
}) {
  return showModalBottomSheet<bool>(
    context: context,
    isScrollControlled: true,
    backgroundColor: const Color(0xFF0E1B38),
    shape: const RoundedRectangleBorder(
      borderRadius: BorderRadius.vertical(top: Radius.circular(20)),
    ),
    builder: (_) => Directionality(
      textDirection: TextDirection.rtl,
      child: _ReviewForm(
        repository: repository,
        courseId: courseId,
        existing: existing,
        myNickname: myNickname,
      ),
    ),
  );
}

class _ReviewForm extends StatefulWidget {
  const _ReviewForm({
    required this.repository,
    required this.courseId,
    this.existing,
    this.myNickname,
  });

  final ReviewRepository repository;
  final int courseId;
  final ReviewItem? existing;
  final String? myNickname;

  @override
  State<_ReviewForm> createState() => _ReviewFormState();
}

class _ReviewFormState extends State<_ReviewForm> {
  static const int _maxLength = 500;
  static const int _nickMin = 2;
  static const int _nickMax = 20;

  late int _rating = widget.existing?.rating ?? 0;
  late bool _useRealName = widget.existing?.useRealName ?? false;
  late final TextEditingController _commentCtrl =
      TextEditingController(text: widget.existing?.comment ?? '');
  late final TextEditingController _nickCtrl =
      TextEditingController(text: widget.myNickname ?? '');

  bool _busy = false;
  String? _error;

  bool get _isEdit => widget.existing != null;

  @override
  void dispose() {
    _commentCtrl.dispose();
    _nickCtrl.dispose();
    super.dispose();
  }

  Future<void> _submit() async {
    if (_rating < 1) {
      setState(() => _error = 'لطفاً امتیاز ۱ تا ۵ ستاره را انتخاب کنید.');
      return;
    }
    final nick = _nickCtrl.text.trim();
    if (!_useRealName && (nick.length < _nickMin || nick.length > _nickMax)) {
      setState(() =>
          _error = 'اسم مستعار باید بین $_nickMin تا $_nickMax حرف باشد.');
      return;
    }
    setState(() {
      _busy = true;
      _error = null;
    });
    try {
      await widget.repository.submit(
        widget.courseId,
        rating: _rating,
        comment: _commentCtrl.text.trim(),
        useRealName: _useRealName,
        nickname: nick.isEmpty ? null : nick,
      );
      if (!mounted) return;
      Navigator.pop(context, true);
    } on ApiException catch (e) {
      _fail(e.statusCode == 403
          ? 'برای ثبت نظر باید درس را گذرانده یا اخذ کرده باشید.'
          : e.message);
    } catch (_) {
      _fail('خطای غیرمنتظره رخ داد. دوباره تلاش کنید.');
    }
  }

  Future<void> _delete() async {
    final confirmed = await showDialog<bool>(
      context: context,
      builder: (ctx) => Directionality(
        textDirection: TextDirection.rtl,
        child: AlertDialog(
          title: const Text('حذف نظر', style: TextStyle(fontSize: 16)),
          content: const Text('آیا از حذف نظر خود مطمئن هستید؟',
              style: TextStyle(fontSize: 13)),
          actions: [
            TextButton(
              onPressed: () => Navigator.pop(ctx, false),
              child: const Text('انصراف'),
            ),
            TextButton(
              onPressed: () => Navigator.pop(ctx, true),
              child: const Text('حذف', style: TextStyle(color: Colors.redAccent)),
            ),
          ],
        ),
      ),
    );
    if (confirmed != true) return;

    setState(() {
      _busy = true;
      _error = null;
    });
    try {
      await widget.repository.deleteMine(widget.courseId);
      if (!mounted) return;
      Navigator.pop(context, true);
    } on ApiException catch (e) {
      _fail(e.message);
    } catch (_) {
      _fail('خطای غیرمنتظره رخ داد. دوباره تلاش کنید.');
    }
  }

  void _fail(String message) {
    if (!mounted) return;
    setState(() {
      _busy = false;
      _error = message;
    });
  }

  InputDecoration _fieldDecoration(String hint) => InputDecoration(
        hintText: hint,
        hintStyle: const TextStyle(color: Colors.white38),
        filled: true,
        fillColor: Colors.white.withOpacity(0.05),
        border: OutlineInputBorder(
          borderRadius: BorderRadius.circular(12),
          borderSide: BorderSide.none,
        ),
      );

  Widget _buildNameChooser() {
    final realName = authController.user?.fullName ?? '';
    return Column(
      crossAxisAlignment: CrossAxisAlignment.start,
      children: [
        const Text('نام نمایشی نظر',
            style: TextStyle(color: Colors.white70, fontSize: 12)),
        const SizedBox(height: 6),
        Wrap(
          spacing: 8,
          children: [
            ChoiceChip(
              label: const Text('نام واقعی'),
              selected: _useRealName,
              onSelected: _busy ? null : (_) => setState(() => _useRealName = true),
            ),
            ChoiceChip(
              label: const Text('اسم مستعار'),
              selected: !_useRealName,
              onSelected: _busy ? null : (_) => setState(() => _useRealName = false),
            ),
          ],
        ),
        const SizedBox(height: 8),
        if (_useRealName)
          Text(
            realName.isEmpty
                ? 'نام پروفایل شما نمایش داده می‌شود.'
                : 'نمایش با نام: $realName',
            style: const TextStyle(color: Colors.white54, fontSize: 12),
          )
        else ...[
          TextField(
            controller: _nickCtrl,
            enabled: !_busy,
            maxLength: _nickMax,
            style: const TextStyle(color: Colors.white, fontSize: 13),
            decoration: _fieldDecoration('اسم مستعار'),
          ),
          const Text(
            'با تغییر اسم مستعار، نام همهٔ نظرهای قبلی شما هم تغییر می‌کند.',
            style: TextStyle(color: Colors.white54, fontSize: 11),
          ),
        ],
      ],
    );
  }

  @override
  Widget build(BuildContext context) {
    return Padding(
      padding: EdgeInsets.only(
        left: 16,
        right: 16,
        top: 20,
        bottom: MediaQuery.of(context).viewInsets.bottom + 16,
      ),
      child: SingleChildScrollView(
        child: Column(
          mainAxisSize: MainAxisSize.min,
          crossAxisAlignment: CrossAxisAlignment.start,
          children: [
            Text(
              _isEdit ? 'ویرایش نظر شما' : 'ثبت نظر جدید',
              style: const TextStyle(
                  fontSize: 16,
                  fontWeight: FontWeight.bold,
                  color: Colors.white),
            ),
            const SizedBox(height: 16),
            Center(
              child: Row(
                mainAxisSize: MainAxisSize.min,
                children: List.generate(5, (i) {
                  final star = i + 1;
                  return IconButton(
                    onPressed:
                        _busy ? null : () => setState(() => _rating = star),
                    iconSize: 34,
                    icon: Icon(
                      star <= _rating
                          ? Icons.star_rounded
                          : Icons.star_outline_rounded,
                      color: const Color(0xFFFACC15),
                    ),
                  );
                }),
              ),
            ),
            const SizedBox(height: 8),
            TextField(
              controller: _commentCtrl,
              enabled: !_busy,
              maxLines: 4,
              maxLength: _maxLength,
              style: const TextStyle(color: Colors.white, fontSize: 13),
              decoration: _fieldDecoration('نظر خود را بنویسید (اختیاری)'),
            ),
            const SizedBox(height: 8),
            _buildNameChooser(),
            if (_error != null) ...[
              const SizedBox(height: 8),
              Text(_error!,
                  style: const TextStyle(color: Colors.redAccent, fontSize: 12)),
            ],
            const SizedBox(height: 12),
            Row(
              children: [
                if (_isEdit)
                  TextButton.icon(
                    onPressed: _busy ? null : _delete,
                    icon: const Icon(Icons.delete_outline_rounded,
                        size: 18, color: Colors.redAccent),
                    label: const Text('حذف نظر',
                        style: TextStyle(color: Colors.redAccent)),
                  ),
                const Spacer(),
                TextButton(
                  onPressed: _busy ? null : () => Navigator.pop(context),
                  child: const Text('انصراف'),
                ),
                const SizedBox(width: 8),
                ElevatedButton(
                  onPressed: _busy ? null : _submit,
                  style: ElevatedButton.styleFrom(
                    backgroundColor: const Color(0xFF1D4ED8),
                    foregroundColor: Colors.white,
                  ),
                  child: _busy
                      ? const SizedBox(
                          width: 18,
                          height: 18,
                          child: CircularProgressIndicator(
                              strokeWidth: 2, color: Colors.white),
                        )
                      : Text(_isEdit ? 'ذخیره' : 'ثبت نظر'),
                ),
              ],
            ),
          ],
        ),
      ),
    );
  }
}