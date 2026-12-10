import 'package:flutter/material.dart';

import '../../../core/network/api_exception.dart';
import '../../../core/theme/app_colors.dart';
import '../../../core/utils/persian_digits.dart';
import '../../report/data/report_models.dart';
import '../../report/presentation/widgets/report_dialog.dart';
import '../data/forum_models.dart';
import '../data/forum_repository.dart';
import 'thread_detail_screen.dart';
import 'widgets/new_thread_sheet.dart';

class ForumTab extends StatefulWidget {
  const ForumTab({
    super.key,
    required this.courseId,
    required this.canWrite,
  });

  final int courseId;
  final bool canWrite;

  @override
  State<ForumTab> createState() => _ForumTabState();
}

class _ForumTabState extends State<ForumTab> {
  final _repo = ForumRepository();

  List<ForumThreadItem> _threads = [];
  int _currentPage = 0;
  bool _isLastPage = true;

  bool _isLoading = true;
  bool _isLoadingMore = false;
  String? _error;

  @override
  void initState() {
    super.initState();
    _loadThreads();
  }

  Future<void> _loadThreads() async {
    setState(() {
      _isLoading = true;
      _error = null;
    });

    try {
      final result = await _repo.fetchThreads(
        widget.courseId,
        page: 0,
        size: 15,
      );
      if (!mounted) return;
      setState(() {
        _threads = List.of(result.content);
        _currentPage = result.page;
        _isLastPage = result.last;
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
        _error = 'خطای غیرمنتظره در دریافت تالار گفتگو رخ داد.';
        _isLoading = false;
      });
    }
  }

  Future<void> _loadMore() async {
    if (_isLoadingMore || _isLastPage) return;

    setState(() => _isLoadingMore = true);
    try {
      final next = await _repo.fetchThreads(
        widget.courseId,
        page: _currentPage + 1,
        size: 15,
      );
      if (!mounted) return;
      setState(() {
        _threads.addAll(next.content);
        _currentPage = next.page;
        _isLastPage = next.last;
        _isLoadingMore = false;
      });
    } on ApiException catch (e) {
      if (!mounted) return;
      setState(() => _isLoadingMore = false);
      _showSnack(e.message, isError: true);
    } catch (_) {
      if (!mounted) return;
      setState(() => _isLoadingMore = false);
      _showSnack('بارگذاری ادامه تالار انجام نشد.', isError: true);
    }
  }

  Future<void> _openNewThreadSheet() async {
    if (!widget.canWrite) return;

    final created = await showModalBottomSheet<ForumThreadItem>(
      context: context,
      isScrollControlled: true,
      backgroundColor: Colors.transparent,
      builder: (_) => NewThreadSheet(courseId: widget.courseId),
    );

    if (created != null && mounted) {
      _showSnack('موضوع جدید با موفقیت منتشر شد.');
      await _loadThreads();
    }
  }

  Future<void> _openThreadDetail(ForumThreadItem item) async {
    await Navigator.push(
      context,
      MaterialPageRoute(
        builder: (_) => ThreadDetailScreen(
          threadId: item.id,
          initialTitle: item.title,
          canWrite: widget.canWrite,
        ),
      ),
    );
    if (mounted) {
      _loadThreads();
    }
  }

  Future<void> _reportThread(ForumThreadItem item) async {
    final reported = await ReportDialog.show(
      context,
      targetType: ReportTargetType.thread,
      targetId: item.id,
    );
    if (reported && mounted) {
      _showSnack('گزارش شما با موفقیت ثبت شد.');
    }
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
    return Column(
      children: [
        _buildTopActionBar(),
        Expanded(
          child: _isLoading
              ? const Center(child: CircularProgressIndicator())
              : _error != null
                  ? _buildErrorView()
                  : _threads.isEmpty
                      ? _buildEmptyView()
                      : RefreshIndicator(
                          onRefresh: _loadThreads,
                          child: ListView.separated(
                            padding: const EdgeInsets.fromLTRB(16, 8, 16, 24),
                            itemCount: _threads.length + (_isLastPage ? 0 : 1),
                            separatorBuilder: (_, __) =>
                                const SizedBox(height: 12),
                            itemBuilder: (context, index) {
                              if (index == _threads.length) {
                                return OutlinedButton.icon(
                                  onPressed: _isLoadingMore ? null : _loadMore,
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
                                        : 'نمایش موضوعات بیشتر',
                                  ),
                                );
                              }

                              final item = _threads[index];
                              return _ThreadCard(
                                item: item,
                                onTap: () => _openThreadDetail(item),
                                onReport: () => _reportThread(item),
                              );
                            },
                          ),
                        ),
        ),
      ],
    );
  }

  Widget _buildTopActionBar() {
    return Padding(
      padding: const EdgeInsets.fromLTRB(16, 12, 16, 8),
      child: Column(
        crossAxisAlignment: CrossAxisAlignment.stretch,
        children: [
          if (!widget.canWrite)
            Container(
              margin: const EdgeInsets.only(bottom: 10),
              padding: const EdgeInsets.symmetric(horizontal: 12, vertical: 10),
              decoration: BoxDecoration(
                color: AppColors.surface,
                borderRadius: BorderRadius.circular(12),
                border: Border.all(color: AppColors.outline),
              ),
              child: const Row(
                children: [
                  Icon(Icons.info_outline_rounded,
                      size: 18, color: AppColors.accent),
                  SizedBox(width: 8),
                  Expanded(
                    child: Text(
                      'فقط خواندن ممکن است؛ برای نوشتن در تالار باید درس را گذرانده یا اخذ کرده باشید.',
                      style: TextStyle(
                        fontSize: 12,
                        color: AppColors.textSecondary,
                        height: 1.5,
                      ),
                    ),
                  ),
                ],
              ),
            ),
          FilledButton.icon(
            onPressed: widget.canWrite ? _openNewThreadSheet : null,
            style: FilledButton.styleFrom(
              minimumSize: const Size(0, 46),
            ),
            icon: const Icon(Icons.add_comment_outlined, size: 19),
            label: const Text('ایجاد موضوع جدید'),
          ),
        ],
      ),
    );
  }

  Widget _buildEmptyView() {
    return Center(
      child: Padding(
        padding: const EdgeInsets.all(24),
        child: Column(
          mainAxisSize: MainAxisSize.min,
          children: [
            const Icon(Icons.forum_outlined,
                size: 52, color: AppColors.textSecondary),
            const SizedBox(height: 12),
            const Text(
              'هنوز موضوعی در تالار این درس ثبت نشده است.',
              textAlign: TextAlign.center,
              style: TextStyle(fontSize: 13, color: AppColors.textSecondary),
            ),
            const SizedBox(height: 10),
            TextButton.icon(
              onPressed: _loadThreads,
              icon: const Icon(Icons.refresh_rounded),
              label: const Text('بروزرسانی'),
            ),
          ],
        ),
      ),
    );
  }

  Widget _buildErrorView() {
    return Center(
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
              style: const TextStyle(color: AppColors.textSecondary, fontSize: 13),
            ),
            const SizedBox(height: 14),
            ElevatedButton.icon(
              onPressed: _loadThreads,
              icon: const Icon(Icons.refresh_rounded),
              label: const Text('تلاش مجدد'),
            ),
          ],
        ),
      ),
    );
  }
}

class _ThreadCard extends StatelessWidget {
  const _ThreadCard({
    required this.item,
    required this.onTap,
    required this.onReport,
  });

  final ForumThreadItem item;
  final VoidCallback onTap;
  final VoidCallback onReport;

  @override
  Widget build(BuildContext context) {
    return Material(
      color: AppColors.surface,
      borderRadius: BorderRadius.circular(16),
      child: InkWell(
        onTap: onTap,
        borderRadius: BorderRadius.circular(16),
        child: Container(
          padding: const EdgeInsets.all(14),
          decoration: BoxDecoration(
            borderRadius: BorderRadius.circular(16),
            border: Border.all(color: AppColors.outline.withValues(alpha: 0.5)),
          ),
          child: Column(
            crossAxisAlignment: CrossAxisAlignment.start,
            children: [
              Row(
                crossAxisAlignment: CrossAxisAlignment.start,
                children: [
                  Expanded(
                    child: Text(
                      item.title,
                      style: const TextStyle(
                        fontSize: 14.5,
                        fontWeight: FontWeight.bold,
                        color: AppColors.textPrimary,
                      ),
                    ),
                  ),
                  IconButton(
                    tooltip: 'گزارش موضوع',
                    visualDensity: VisualDensity.compact,
                    icon: const Icon(
                      Icons.flag_outlined,
                      size: 18,
                      color: AppColors.textSecondary,
                    ),
                    onPressed: onReport,
                  ),
                ],
              ),
              const SizedBox(height: 6),
              Text(
                item.content,
                maxLines: 2,
                overflow: TextOverflow.ellipsis,
                style: const TextStyle(
                  fontSize: 12.5,
                  height: 1.6,
                  color: AppColors.textSecondary,
                ),
              ),
              const SizedBox(height: 12),
              Row(
                mainAxisAlignment: MainAxisAlignment.spaceBetween,
                children: [
                  Row(
                    children: [
                      const Icon(Icons.person_outline_rounded,
                          size: 15, color: AppColors.accent),
                      const SizedBox(width: 4),
                      Text(
                        item.authorName,
                        style: const TextStyle(
                          fontSize: 11.5,
                          color: AppColors.accent,
                        ),
                      ),
                    ],
                  ),
                  Container(
                    padding:
                        const EdgeInsets.symmetric(horizontal: 8, vertical: 3),
                    decoration: BoxDecoration(
                      color: AppColors.tagBg,
                      borderRadius: BorderRadius.circular(8),
                    ),
                    child: Row(
                      children: [
                        const Icon(Icons.chat_bubble_outline_rounded,
                            size: 13, color: AppColors.primaryLight),
                        const SizedBox(width: 4),
                        Text(
                          '${toPersianDigits(item.postsCount)} پاسخ',
                          style: const TextStyle(
                            fontSize: 11,
                            color: AppColors.badgeText,
                          ),
                        ),
                      ],
                    ),
                  ),
                ],
              ),
            ],
          ),
        ),
      ),
    );
  }
}