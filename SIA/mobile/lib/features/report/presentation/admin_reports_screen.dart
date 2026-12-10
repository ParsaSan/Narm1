import 'package:flutter/material.dart';

import '../../../core/network/api_exception.dart';
import '../../../core/theme/app_colors.dart';
import '../../../core/utils/persian_digits.dart';
import '../../../shared/layout/sia_app_bar.dart';
import '../../auth/state/auth_controller.dart';
import '../data/report_models.dart';
import '../data/report_repository.dart';

class AdminReportsScreen extends StatefulWidget {
  const AdminReportsScreen({super.key});

  @override
  State<AdminReportsScreen> createState() => _AdminReportsScreenState();
}

class _AdminReportsScreenState extends State<AdminReportsScreen> {
  final _repo = ReportRepository();

  ReportStatus? _selectedStatus = ReportStatus.pending;
  List<ReportItem> _reports = [];
  bool _isLoading = true;
  String? _error;

  bool get _isAdmin =>
      (authController.user?.role ?? '').toUpperCase() == 'ADMIN';

  @override
  void initState() {
    super.initState();
    if (_isAdmin) {
      _loadReports();
    } else {
      _isLoading = false;
    }
  }

  Future<void> _loadReports() async {
    setState(() {
      _isLoading = true;
      _error = null;
    });

    try {
      final list = await _repo.fetchAdminReports(status: _selectedStatus);
      if (!mounted) return;
      setState(() {
        _reports = list;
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
        _error = 'خطا در دریافت گزارش‌ها رخ داد.';
        _isLoading = false;
      });
    }
  }

  Future<void> _handleAction(ReportItem report, ReportAction action) async {
    final isDelete = action == ReportAction.deleteContent;
    final noteController = TextEditingController();

    final confirmed = await showDialog<bool>(
      context: context,
      builder: (context) => Directionality(
        textDirection: TextDirection.rtl,
        child: AlertDialog(
          backgroundColor: AppColors.surface,
          shape:
              RoundedRectangleBorder(borderRadius: BorderRadius.circular(18)),
          title: Text(
            isDelete ? 'تایید گزارش و حذف محتوا' : 'رد گزارش',
            style: const TextStyle(fontSize: 16, fontWeight: FontWeight.bold),
          ),
          content: Column(
            mainAxisSize: MainAxisSize.min,
            crossAxisAlignment: CrossAxisAlignment.stretch,
            children: [
              Text(
                isDelete
                    ? 'با تایید این گزینه، محتوای گزارش‌شده برای همیشه حذف می‌شود. مطمئن هستید؟'
                    : 'گزارش رد می‌شود و محتوا بدون تغییر باقی می‌ماند.',
                style: const TextStyle(
                  fontSize: 12.5,
                  color: AppColors.textSecondary,
                  height: 1.6,
                ),
              ),
              const SizedBox(height: 12),
              TextField(
                controller: noteController,
                maxLines: 2,
                maxLength: 500,
                decoration: const InputDecoration(
                  labelText: 'یادداشت بررسی (اختیاری)',
                ),
              ),
            ],
          ),
          actions: [
            TextButton(
              onPressed: () => Navigator.pop(context, false),
              child: const Text('انصراف'),
            ),
            FilledButton(
              onPressed: () => Navigator.pop(context, true),
              style: FilledButton.styleFrom(
                minimumSize: const Size(110, 42),
                backgroundColor:
                    isDelete ? AppColors.error : AppColors.primary,
                foregroundColor:
                    isDelete ? AppColors.onError : Colors.white,
              ),
              child: Text(isDelete ? 'حذف محتوا' : 'رد گزارش'),
            ),
          ],
        ),
      ),
    );

    final note = noteController.text.trim();
    noteController.dispose();

    if (confirmed != true) return;

    try {
      await _repo.resolveReport(
        reportId: report.id,
        action: action,
        note: note.isEmpty ? null : note,
      );
      if (!mounted) return;
      ScaffoldMessenger.of(context).showSnackBar(
        SnackBar(
          backgroundColor: AppColors.teamBg,
          content: Text(
            isDelete
                ? 'محتوا حذف و گزارش بسته شد.'
                : 'گزارش با موفقیت رد شد.',
            style: const TextStyle(color: AppColors.teamIcon),
          ),
        ),
      );
      _loadReports();
    } on ApiException catch (e) {
      if (!mounted) return;
      ScaffoldMessenger.of(context).showSnackBar(
        SnackBar(
          backgroundColor: AppColors.errorBg,
          content: Text(
            e.message,
            style: const TextStyle(color: AppColors.error),
          ),
        ),
      );
    }
  }

  @override
  Widget build(BuildContext context) {
    if (!_isAdmin) {
      return const Directionality(
        textDirection: TextDirection.rtl,
        child: Scaffold(
          appBar: SiaAppBar(),
          body: Center(
            child: Padding(
              padding: EdgeInsets.all(24),
              child: Column(
                mainAxisSize: MainAxisSize.min,
                children: [
                  Icon(Icons.lock_outline_rounded,
                      size: 56, color: AppColors.error),
                  SizedBox(height: 12),
                  Text(
                    'دسترسی غیرمجاز',
                    style: TextStyle(fontSize: 17, fontWeight: FontWeight.bold),
                  ),
                  SizedBox(height: 6),
                  Text(
                    'فقط مدیر (ADMIN) به صفحهٔ مدیریت گزارش‌ها دسترسی دارد.',
                    textAlign: TextAlign.center,
                    style: TextStyle(
                        fontSize: 13, color: AppColors.textSecondary),
                  ),
                ],
              ),
            ),
          ),
        ),
      );
    }

    return Directionality(
      textDirection: TextDirection.rtl,
      child: Scaffold(
        appBar: SiaAppBar(
          actions: [
            IconButton(
              tooltip: 'بروزرسانی',
              icon: const Icon(Icons.refresh_rounded),
              onPressed: _loadReports,
            ),
          ],
        ),
        body: Column(
          children: [
            _buildFilterBar(),
            Expanded(
              child: _isLoading
                  ? const Center(child: CircularProgressIndicator())
                  : _error != null
                      ? _buildErrorView()
                      : _reports.isEmpty
                          ? _buildEmptyView()
                          : RefreshIndicator(
                              onRefresh: _loadReports,
                              child: ListView.separated(
                                padding: const EdgeInsets.all(16),
                                itemCount: _reports.length,
                                separatorBuilder: (_, __) =>
                                    const SizedBox(height: 12),
                                itemBuilder: (context, index) {
                                  final item = _reports[index];
                                  return _ReportCard(
                                    report: item,
                                    onDeleteContent: item.status ==
                                            ReportStatus.pending
                                        ? () => _handleAction(
                                            item, ReportAction.deleteContent)
                                        : null,
                                    onReject: item.status ==
                                            ReportStatus.pending
                                        ? () => _handleAction(
                                            item, ReportAction.reject)
                                        : null,
                                  );
                                },
                              ),
                            ),
            ),
          ],
        ),
      ),
    );
  }

  Widget _buildFilterBar() {
    final filters = <(String, ReportStatus?)>[
      ('در انتظار بررسی', ReportStatus.pending),
      ('حذف‌شده‌ها', ReportStatus.resolved),
      ('ردشده‌ها', ReportStatus.rejected),
      ('همه', null),
    ];

    return Container(
      width: double.infinity,
      padding: const EdgeInsets.fromLTRB(16, 12, 16, 12),
      decoration: const BoxDecoration(
        color: AppColors.surface,
        border: Border(bottom: BorderSide(color: AppColors.outline, width: 0.6)),
      ),
      child: Column(
        crossAxisAlignment: CrossAxisAlignment.start,
        children: [
          const Text(
            'مدیریت گزارش‌های کاربران',
            style: TextStyle(fontSize: 15, fontWeight: FontWeight.bold),
          ),
          const SizedBox(height: 10),
          SingleChildScrollView(
            scrollDirection: Axis.horizontal,
            child: Row(
              children: filters.map((entry) {
                final label = entry.$1;
                final status = entry.$2;
                final selected = _selectedStatus == status;
                return Padding(
                  padding: const EdgeInsetsDirectional.only(end: 8),
                  child: ChoiceChip(
                    label: Text(
                      label,
                      style: TextStyle(
                        fontSize: 12,
                        color:
                            selected ? Colors.white : AppColors.textSecondary,
                      ),
                    ),
                    selected: selected,
                    selectedColor: AppColors.primary,
                    backgroundColor: AppColors.background,
                    side: const BorderSide(color: AppColors.outline),
                    onSelected: (_) {
                      setState(() => _selectedStatus = status);
                      _loadReports();
                    },
                  ),
                );
              }).toList(),
            ),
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
            const Icon(Icons.verified_outlined,
                size: 56, color: AppColors.teamIcon),
            const SizedBox(height: 12),
            const Text(
              'گزارشی در این وضعیت وجود ندارد.',
              style: TextStyle(fontSize: 13.5, color: AppColors.textSecondary),
            ),
            const SizedBox(height: 10),
            TextButton.icon(
              onPressed: _loadReports,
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
                size: 52, color: AppColors.error),
            const SizedBox(height: 12),
            Text(
              _error ?? 'خطای نامشخص',
              textAlign: TextAlign.center,
              style: const TextStyle(
                  fontSize: 13, color: AppColors.textSecondary),
            ),
            const SizedBox(height: 14),
            ElevatedButton.icon(
              onPressed: _loadReports,
              icon: const Icon(Icons.refresh_rounded),
              label: const Text('تلاش مجدد'),
            ),
          ],
        ),
      ),
    );
  }
}

class _ReportCard extends StatelessWidget {
  const _ReportCard({
    required this.report,
    this.onDeleteContent,
    this.onReject,
  });

  final ReportItem report;
  final VoidCallback? onDeleteContent;
  final VoidCallback? onReject;

  @override
  Widget build(BuildContext context) {
    return Container(
      padding: const EdgeInsets.all(14),
      decoration: BoxDecoration(
        color: AppColors.surface,
        borderRadius: BorderRadius.circular(16),
        border: Border.all(color: AppColors.outline.withValues(alpha: 0.6)),
      ),
      child: Column(
        crossAxisAlignment: CrossAxisAlignment.start,
        children: [
          // نوع هدف + وضعیت گزارش
          Row(
            mainAxisAlignment: MainAxisAlignment.spaceBetween,
            children: [
              Container(
                padding:
                    const EdgeInsets.symmetric(horizontal: 8, vertical: 3),
                decoration: BoxDecoration(
                  color: AppColors.tagBg,
                  borderRadius: BorderRadius.circular(8),
                ),
                child: Text(
                  '${report.targetType.label} #${toPersianDigits(report.targetId)}',
                  style: const TextStyle(
                    fontSize: 11,
                    fontWeight: FontWeight.w600,
                    color: AppColors.accent,
                  ),
                ),
              ),
              _StatusBadge(status: report.status),
            ],
          ),
          const SizedBox(height: 10),

          // پیش‌نمایش محتوای گزارش‌شده
          Container(
            width: double.infinity,
            padding: const EdgeInsets.all(10),
            decoration: BoxDecoration(
              color: AppColors.background.withValues(alpha: 0.7),
              borderRadius: BorderRadius.circular(10),
              border: Border.all(color: AppColors.outline.withValues(alpha: 0.4)),
            ),
            child: Column(
              crossAxisAlignment: CrossAxisAlignment.start,
              children: [
                if (report.targetAuthorName != null &&
                    report.targetAuthorName!.isNotEmpty) ...[
                  Text(
                    'نویسنده محتوا: ${report.targetAuthorName}',
                    style: const TextStyle(
                      fontSize: 11,
                      fontWeight: FontWeight.w600,
                      color: AppColors.primaryLight,
                    ),
                  ),
                  const SizedBox(height: 4),
                ],
                Text(
                  report.targetPreview.isEmpty
                      ? '(بدون متن)'
                      : report.targetPreview,
                  style: TextStyle(
                    fontSize: 12.5,
                    height: 1.6,
                    color: report.targetExists
                        ? AppColors.textPrimary
                        : AppColors.textSecondary,
                  ),
                ),
              ],
            ),
          ),

          const SizedBox(height: 10),

          // دلیل گزارش و گزارش‌دهنده
          Text(
            'دلیل گزارش: ${report.reason}',
            style: const TextStyle(
              fontSize: 12.5,
              color: AppColors.error,
              height: 1.5,
            ),
          ),
          const SizedBox(height: 6),
          Row(
            mainAxisAlignment: MainAxisAlignment.spaceBetween,
            children: [
              Text(
                'گزارش‌دهنده: ${report.reporterName}',
                style: const TextStyle(
                    fontSize: 11.5, color: AppColors.textSecondary),
              ),
              if (report.createdAt != null)
                Text(
                  _formatDate(report.createdAt!),
                  style: const TextStyle(
                      fontSize: 11, color: AppColors.textSecondary),
                ),
            ],
          ),

          if (report.resolvedByName != null) ...[
            const SizedBox(height: 8),
            Text(
              'بررسی‌شده توسط: ${report.resolvedByName}'
              '${report.resolutionNote != null && report.resolutionNote!.isNotEmpty ? ' • ${report.resolutionNote}' : ''}',
              style: const TextStyle(
                fontSize: 11.5,
                color: AppColors.teamIcon,
              ),
            ),
          ],

          if (onDeleteContent != null || onReject != null) ...[
            const SizedBox(height: 12),
            const Divider(height: 1, color: AppColors.outline),
            const SizedBox(height: 10),
            Row(
              children: [
                if (onReject != null)
                  Expanded(
                    child: OutlinedButton.icon(
                      onPressed: onReject,
                      style: OutlinedButton.styleFrom(
                        minimumSize: const Size(0, 42),
                      ),
                      icon: const Icon(Icons.close_rounded, size: 18),
                      label: const Text('رد گزارش',
                          style: TextStyle(fontSize: 12.5)),
                    ),
                  ),
                if (onReject != null && onDeleteContent != null)
                  const SizedBox(width: 10),
                if (onDeleteContent != null)
                  Expanded(
                    child: FilledButton.icon(
                      onPressed: onDeleteContent,
                      style: FilledButton.styleFrom(
                        minimumSize: const Size(0, 42),
                        backgroundColor: AppColors.error,
                        foregroundColor: AppColors.onError,
                      ),
                      icon: const Icon(Icons.delete_forever_rounded, size: 18),
                      label: const Text('حذف محتوا',
                          style: TextStyle(fontSize: 12.5)),
                    ),
                  ),
              ],
            ),
          ],
        ],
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

class _StatusBadge extends StatelessWidget {
  const _StatusBadge({required this.status});

  final ReportStatus status;

  @override
  Widget build(BuildContext context) {
    final (Color bg, Color fg) = switch (status) {
      ReportStatus.pending => (AppColors.badgeBg, AppColors.badgeText),
      ReportStatus.resolved => (AppColors.teamBg, AppColors.teamIcon),
      ReportStatus.rejected => (AppColors.errorBg, AppColors.error),
    };

    return Container(
      padding: const EdgeInsets.symmetric(horizontal: 8, vertical: 3),
      decoration: BoxDecoration(
        color: bg,
        borderRadius: BorderRadius.circular(8),
      ),
      child: Text(
        status.label,
        style: TextStyle(
          fontSize: 10.5,
          fontWeight: FontWeight.w600,
          color: fg,
        ),
      ),
    );
  }
}