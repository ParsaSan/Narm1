import 'package:flutter/material.dart';

import '../../../core/network/api_exception.dart';
import '../../../core/theme/app_colors.dart';
import '../../../core/utils/persian_digits.dart';
import '../../report/data/report_models.dart';
import '../../report/presentation/widgets/report_dialog.dart';
import '../data/forum_models.dart';
import '../data/forum_repository.dart';
import 'widgets/forum_post_tile.dart';

class ThreadDetailScreen extends StatefulWidget {
  const ThreadDetailScreen({
    super.key,
    required this.threadId,
    required this.initialTitle,
    required this.canWrite,
  });

  final int threadId;
  final String initialTitle;
  final bool canWrite;

  @override
  State<ThreadDetailScreen> createState() => _ThreadDetailScreenState();
}

class _ThreadDetailScreenState extends State<ThreadDetailScreen> {
  final _repo = ForumRepository();
  final _postController = TextEditingController();

  ForumThreadDetail? _detail;
  List<ForumPostItem> _posts = [];
  int _currentPage = 0;
  bool _isLastPage = true;

  bool _isLoading = true;
  bool _isLoadingMore = false;
  bool _isSending = false;
  String? _error;

  ForumPostItem? _replyingTo;

  @override
  void initState() {
    super.initState();
    _loadInitial();
  }

  @override
  void dispose() {
    _postController.dispose();
    super.dispose();
  }

  Future<void> _loadInitial() async {
    setState(() {
      _isLoading = true;
      _error = null;
    });

    try {
      final detail = await _repo.fetchThreadDetail(
        widget.threadId,
        page: 0,
        size: 15,
      );
      if (!mounted) return;
      setState(() {
        _detail = detail;
        _posts = List.of(detail.posts.content);
        _currentPage = detail.posts.page;
        _isLastPage = detail.posts.last;
        _isLoading = false;
      });
    } on ApiException catch (e) {
      if (!mounted) return;
      setState(() {
        _error = e.message;
        _isLoading = false;
      });
    } catch (_) {
      if (!mounted) return;
      setState(() {
        _error = 'خطا در دریافت اطلاعات موضوع تالار.';
        _isLoading = false;
      });
    }
  }

  Future<void> _loadMorePosts() async {
    if (_isLoadingMore || _isLastPage) return;

    setState(() => _isLoadingMore = true);
    try {
      final next = await _repo.fetchThreadDetail(
        widget.threadId,
        page: _currentPage + 1,
        size: 15,
      );
      if (!mounted) return;
      setState(() {
        _posts.addAll(next.posts.content);
        _currentPage = next.posts.page;
        _isLastPage = next.posts.last;
        _isLoadingMore = false;
      });
    } on ApiException catch (e) {
      if (!mounted) return;
      setState(() => _isLoadingMore = false);
      _showSnack(e.message, isError: true);
    } catch (_) {
      if (!mounted) return;
      setState(() => _isLoadingMore = false);
      _showSnack('دریافت ادامه پست‌ها انجام نشد.', isError: true);
    }
  }

  Future<void> _sendPost() async {
    final text = _postController.text.trim();
    if (text.isEmpty) {
      _showSnack('متن پیام را وارد کنید.', isError: true);
      return;
    }

    FocusScope.of(context).unfocus();
    setState(() => _isSending = true);

    try {
      await _repo.createPost(
        threadId: widget.threadId,
        content: text,
        parentPostId: _replyingTo?.id,
      );
      if (!mounted) return;
      _postController.clear();
      setState(() {
        _replyingTo = null;
        _isSending = false;
      });
      await _loadInitial();
    } on ApiException catch (e) {
      if (!mounted) return;
      setState(() => _isSending = false);
      _showSnack(e.message, isError: true);
    } catch (_) {
      if (!mounted) return;
      setState(() => _isSending = false);
      _showSnack('ثبت پیام انجام نشد.', isError: true);
    }
  }

  Future<void> _deletePost(ForumPostItem post) async {
    final confirmed = await _confirmDelete('حذف پیام', 'آیا از حذف این پیام مطمئن هستید؟');
    if (!confirmed) return;

    try {
      await _repo.deletePost(post.id);
      if (!mounted) return;
      _showSnack('پیام با موفقیت حذف شد.');
      await _loadInitial();
    } on ApiException catch (e) {
      if (!mounted) return;
      _showSnack(e.message, isError: true);
    }
  }

  Future<void> _deleteThread() async {
    final confirmed = await _confirmDelete(
      'حذف موضوع تالار',
      'آیا از حذف این موضوع و تمام پست‌های آن مطمئن هستید؟',
    );
    if (!confirmed) return;

    try {
      await _repo.deleteThread(widget.threadId);
      if (!mounted) return;
      Navigator.of(context).pop(true);
    } on ApiException catch (e) {
      if (!mounted) return;
      _showSnack(e.message, isError: true);
    }
  }

  Future<void> _reportTarget(ReportTargetType type, int id) async {
    final reported = await ReportDialog.show(
      context,
      targetType: type,
      targetId: id,
    );
    if (reported && mounted) {
      _showSnack('گزارش شما با موفقیت ثبت شد.');
    }
  }

  Future<bool> _confirmDelete(String title, String message) async {
    final result = await showDialog<bool>(
      context: context,
      builder: (context) => Directionality(
        textDirection: TextDirection.rtl,
        child: AlertDialog(
          backgroundColor: AppColors.surface,
          title: Text(title, style: const TextStyle(fontSize: 16)),
          content: Text(
            message,
            style: const TextStyle(fontSize: 13, color: AppColors.textSecondary),
          ),
          actions: [
            TextButton(
              onPressed: () => Navigator.pop(context, false),
              child: const Text('انصراف'),
            ),
            ElevatedButton(
              style: ElevatedButton.styleFrom(backgroundColor: AppColors.error),
              onPressed: () => Navigator.pop(context, true),
              child: const Text(
                'حذف',
                style: TextStyle(color: AppColors.onError),
              ),
            ),
          ],
        ),
      ),
    );
    return result == true;
  }

  void _showSnack(String message, {bool isError = false}) {
    ScaffoldMessenger.of(context)
      ..hideCurrentSnackBar()
      ..showSnackBar(
        SnackBar(
          backgroundColor: isError ? AppColors.errorBg : AppColors.teamBg,
          content: Text(
            message,
            style: TextStyle(
              color: isError ? AppColors.error : AppColors.teamIcon,
            ),
          ),
        ),
      );
  }

  @override
  Widget build(BuildContext context) {
    return Directionality(
      textDirection: TextDirection.rtl,
      child: Scaffold(
        appBar: AppBar(
          title: Text(
            _detail?.title ?? widget.initialTitle,
            overflow: TextOverflow.ellipsis,
            style: const TextStyle(fontSize: 15, fontWeight: FontWeight.bold),
          ),
          actions: [
            if (_detail != null)
              IconButton(
                tooltip: 'گزارش موضوع',
                icon: const Icon(Icons.flag_outlined),
                onPressed: () =>
                    _reportTarget(ReportTargetType.thread, widget.threadId),
              ),
            if (_detail?.canDelete == true)
              IconButton(
                tooltip: 'حذف موضوع',
                icon: const Icon(Icons.delete_outline_rounded, color: AppColors.error),
                onPressed: _deleteThread,
              ),
          ],
        ),
        body: _isLoading
            ? const Center(child: CircularProgressIndicator())
            : _error != null || _detail == null
                ? Center(
                    child: Padding(
                      padding: const EdgeInsets.all(24),
                      child: Column(
                        mainAxisSize: MainAxisSize.min,
                        children: [
                          const Icon(Icons.cloud_off_rounded,
                              size: 48, color: AppColors.error),
                          const SizedBox(height: 12),
                          Text(
                            _error ?? 'خطای نامشخص',
                            textAlign: TextAlign.center,
                            style: const TextStyle(color: AppColors.textSecondary),
                          ),
                          const SizedBox(height: 14),
                          ElevatedButton.icon(
                            onPressed: _loadInitial,
                            icon: const Icon(Icons.refresh_rounded),
                            label: const Text('تلاش مجدد'),
                          ),
                        ],
                      ),
                    ),
                  )
                : Column(
                    children: [
                      Expanded(
                        child: RefreshIndicator(
                          onRefresh: _loadInitial,
                          child: ListView(
                            padding: const EdgeInsets.all(16),
                            children: [
                              _buildThreadHeaderCard(_detail!),
                              const SizedBox(height: 16),
                              Text(
                                'پاسخ‌ها (${toPersianDigits(_detail!.postsCount)})',
                                style: const TextStyle(
                                  fontSize: 13.5,
                                  fontWeight: FontWeight.bold,
                                  color: AppColors.textSecondary,
                                ),
                              ),
                              const SizedBox(height: 10),
                              if (_posts.isEmpty)
                                Container(
                                  padding: const EdgeInsets.all(20),
                                  decoration: BoxDecoration(
                                    color: AppColors.surface,
                                    borderRadius: BorderRadius.circular(14),
                                    border: Border.all(
                                      color: AppColors.outline.withValues(alpha: 0.4),
                                    ),
                                  ),
                                  child: const Text(
                                    'هنوز پاسخی برای این موضوع ثبت نشده است.',
                                    textAlign: TextAlign.center,
                                    style: TextStyle(
                                      fontSize: 12.5,
                                      color: AppColors.textSecondary,
                                    ),
                                  ),
                                )
                              else
                                ..._posts.map(
                                  (post) => Padding(
                                    padding: const EdgeInsets.only(bottom: 10),
                                    child: ForumPostTile(
                                      post: post,
                                      canReply: widget.canWrite,
                                      onReply: () =>
                                          setState(() => _replyingTo = post),
                                      onReport: () => _reportTarget(
                                        ReportTargetType.post,
                                        post.id,
                                      ),
                                      onDelete: post.canDelete
                                          ? () => _deletePost(post)
                                          : null,
                                    ),
                                  ),
                                ),
                              if (!_isLastPage) ...[
                                const SizedBox(height: 6),
                                OutlinedButton.icon(
                                  onPressed:
                                      _isLoadingMore ? null : _loadMorePosts,
                                  icon: _isLoadingMore
                                      ? const SizedBox(
                                          width: 16,
                                          height: 16,
                                          child: CircularProgressIndicator(
                                              strokeWidth: 2),
                                        )
                                      : const Icon(Icons.expand_more_rounded),
                                  label: Text(
                                    _isLoadingMore
                                        ? 'در حال بارگذاری...'
                                        : 'نمایش پاسخ‌های بیشتر',
                                  ),
                                ),
                              ],
                            ],
                          ),
                        ),
                      ),
                      _buildComposer(),
                    ],
                  ),
      ),
    );
  }

  Widget _buildThreadHeaderCard(ForumThreadDetail d) {
    return Container(
      padding: const EdgeInsets.all(16),
      decoration: BoxDecoration(
        color: AppColors.surface,
        borderRadius: BorderRadius.circular(16),
        border: Border.all(color: AppColors.primaryLight.withValues(alpha: 0.3)),
      ),
      child: Column(
        crossAxisAlignment: CrossAxisAlignment.start,
        children: [
          Text(
            d.title,
            style: const TextStyle(
              fontSize: 16,
              fontWeight: FontWeight.bold,
              color: AppColors.textPrimary,
            ),
          ),
          const SizedBox(height: 6),
          Row(
            children: [
              const Icon(Icons.person_outline_rounded,
                  size: 15, color: AppColors.accent),
              const SizedBox(width: 4),
              Text(
                d.authorName,
                style: const TextStyle(fontSize: 12, color: AppColors.accent),
              ),
              if (d.createdAt != null) ...[
                const SizedBox(width: 10),
                Text(
                  _formatDate(d.createdAt!),
                  style: const TextStyle(
                      fontSize: 11, color: AppColors.textSecondary),
                ),
              ],
            ],
          ),
          const SizedBox(height: 12),
          Text(
            d.content,
            style: const TextStyle(
              fontSize: 13.5,
              height: 1.75,
              color: AppColors.textPrimary,
            ),
          ),
        ],
      ),
    );
  }

  Widget _buildComposer() {
    if (!widget.canWrite) {
      return Container(
        width: double.infinity,
        padding: const EdgeInsets.symmetric(horizontal: 16, vertical: 14),
        decoration: const BoxDecoration(
          color: AppColors.surface,
          border: Border(top: BorderSide(color: AppColors.outline)),
        ),
        child: const Row(
          children: [
            Icon(Icons.lock_outline_rounded,
                size: 18, color: AppColors.textSecondary),
            SizedBox(width: 8),
            Expanded(
              child: Text(
                'برای نوشتن در تالار باید این درس را گذرانده یا اخذ کرده باشید.',
                style: TextStyle(fontSize: 12, color: AppColors.textSecondary),
              ),
            ),
          ],
        ),
      );
    }

    return Container(
      padding: const EdgeInsets.fromLTRB(12, 8, 12, 12),
      decoration: const BoxDecoration(
        color: AppColors.surface,
        border: Border(top: BorderSide(color: AppColors.outline)),
      ),
      child: SafeArea(
        top: false,
        child: Column(
          mainAxisSize: MainAxisSize.min,
          children: [
            if (_replyingTo != null)
              Container(
                margin: const EdgeInsets.only(bottom: 8),
                padding:
                    const EdgeInsets.symmetric(horizontal: 10, vertical: 6),
                decoration: BoxDecoration(
                  color: AppColors.tagBg,
                  borderRadius: BorderRadius.circular(10),
                ),
                child: Row(
                  children: [
                    const Icon(Icons.reply_rounded,
                        size: 16, color: AppColors.accent),
                    const SizedBox(width: 6),
                    Expanded(
                      child: Text(
                        'در پاسخ به ${_replyingTo!.authorName}',
                        overflow: TextOverflow.ellipsis,
                        style: const TextStyle(
                            fontSize: 12, color: AppColors.accent),
                      ),
                    ),
                    InkWell(
                      onTap: () => setState(() => _replyingTo = null),
                      child: const Icon(Icons.close_rounded,
                          size: 18, color: AppColors.textSecondary),
                    ),
                  ],
                ),
              ),
            Row(
              children: [
                Expanded(
                  child: TextField(
                    controller: _postController,
                    enabled: !_isSending,
                    minLines: 1,
                    maxLines: 3,
                    decoration: InputDecoration(
                      hintText: _replyingTo == null
                          ? 'پاسخ خود را بنویسید...'
                          : 'متن پاسخ به پیام...',
                      contentPadding: const EdgeInsets.symmetric(
                        horizontal: 14,
                        vertical: 10,
                      ),
                    ),
                  ),
                ),
                const SizedBox(width: 8),
                FilledButton(
                  onPressed: _isSending ? null : _sendPost,
                  style: FilledButton.styleFrom(
                    minimumSize: const Size(52, 48),
                    padding: EdgeInsets.zero,
                  ),
                  child: _isSending
                      ? const SizedBox(
                          width: 20,
                          height: 20,
                          child: CircularProgressIndicator(strokeWidth: 2),
                        )
                      : const Icon(Icons.send_rounded),
                ),
              ],
            ),
          ],
        ),
      ),
    );
  }

  String _formatDate(DateTime dt) {
    final local = dt.toLocal();
    final date =
        '${local.year}/${local.month.toString().padLeft(2, '0')}/${local.day.toString().padLeft(2, '0')}';
    final time =
        '${local.hour.toString().padLeft(2, '0')}:${local.minute.toString().padLeft(2, '0')}';
    return toPersianDigits('$date • $time');
  }
}