import 'package:flutter/material.dart';

import '../../../core/network/api_exception.dart';
import '../data/review_models.dart';
import '../data/review_repository.dart';
import 'review_form.dart';

class ReviewsTab extends StatefulWidget {
  const ReviewsTab({
    super.key,
    required this.courseId,
    required this.canContribute,
    ReviewRepository? repository,
  }) : _repository = repository;

  final int courseId;

  /// آیا کاربر اجازهٔ ثبت نظر دارد؟ (فقط برای نمایش؛ امنیت واقعی با بک است)
  final bool canContribute;
  final ReviewRepository? _repository;

  @override
  State<ReviewsTab> createState() => _ReviewsTabState();
}

class _ReviewsTabState extends State<ReviewsTab> {
  static const Color cardColor = Color(0xFF0E1B38);
  static const Color primaryBlue = Color(0xFF1D4ED8);
  static const Color starColor = Color(0xFFFACC15);

  late final ReviewRepository _repo =
      widget._repository ?? MockReviewRepository();

  ReviewSummary? _summary;
  bool _loading = true;
  String? _error;

  @override
  void initState() {
    super.initState();
    _load();
  }

  Future<void> _load() async {
    setState(() {
      _loading = true;
      _error = null;
    });
    try {
      final s = await _repo.fetch(widget.courseId);
      if (!mounted) return;
      setState(() {
        _summary = s;
        _loading = false;
      });
    } on ApiException catch (e) {
      if (!mounted) return;
      setState(() {
        _error = e.message;
        _loading = false;
      });
    } catch (_) {
      if (!mounted) return;
      setState(() {
        _error = 'خطای غیرمنتظره در دریافت نظرها رخ داد.';
        _loading = false;
      });
    }
  }

  @override
  Widget build(BuildContext context) {
    if (_loading) return const Center(child: CircularProgressIndicator());

    final s = _summary;
    if (_error != null || s == null) {
      return Center(
        child: Padding(
          padding: const EdgeInsets.all(24),
          child: Column(
            mainAxisSize: MainAxisSize.min,
            children: [
              const Icon(Icons.cloud_off_rounded,
                  color: Colors.white54, size: 44),
              const SizedBox(height: 12),
              Text(
                _error ?? 'خطای نامشخص',
                textAlign: TextAlign.center,
                style: const TextStyle(color: Colors.white70, fontSize: 13),
              ),
              const SizedBox(height: 16),
              ElevatedButton.icon(
                onPressed: _load,
                icon: const Icon(Icons.refresh_rounded, size: 18),
                label: const Text('تلاش مجدد'),
                style: ElevatedButton.styleFrom(
                  backgroundColor: primaryBlue,
                  foregroundColor: Colors.white,
                ),
              ),
            ],
          ),
        ),
      );
    }

    return RefreshIndicator(
      onRefresh: _load,
      child: ListView(
        padding: const EdgeInsets.all(16),
        children: [
          _buildSummaryCard(s),
          const SizedBox(height: 12),
          _buildActionArea(s),
          const SizedBox(height: 12),
          if (s.reviews.isEmpty)
            const Padding(
              padding: EdgeInsets.symmetric(vertical: 32),
              child: Center(
                child: Text(
                  'هنوز نظری برای این استاد ثبت نشده است.',
                  style: TextStyle(color: Colors.white60, fontSize: 13),
                ),
              ),
            )
          else
            ...s.reviews.map(_buildReviewTile),
        ],
      ),
    );
  }

  Widget _buildSummaryCard(ReviewSummary s) {
    return Container(
      padding: const EdgeInsets.all(16),
      decoration: BoxDecoration(
        color: cardColor,
        borderRadius: BorderRadius.circular(16),
        border: Border.all(color: Colors.white.withOpacity(0.06)),
      ),
      child: Row(
        crossAxisAlignment: CrossAxisAlignment.center,
        children: [
          Column(
            mainAxisSize: MainAxisSize.min,
            children: [
              Text(
                s.count == 0 ? '—' : s.average.toStringAsFixed(1),
                style: const TextStyle(
                    fontSize: 32,
                    fontWeight: FontWeight.bold,
                    color: Colors.white),
              ),
              const SizedBox(height: 4),
              _Stars(value: s.average.round(), size: 14),
              const SizedBox(height: 4),
              Text('${s.count} نظر',
                  style: const TextStyle(color: Colors.white60, fontSize: 11)),
            ],
          ),
          const SizedBox(width: 20),
          Expanded(
            child: Column(
              children: [
                for (var star = 5; star >= 1; star--)
                  _buildDistRow(star, s.distribution[star] ?? 0, s.count),
              ],
            ),
          ),
        ],
      ),
    );
  }

  Widget _buildDistRow(int star, int n, int total) {
    final fraction = total == 0 ? 0.0 : n / total;
    return Padding(
      padding: const EdgeInsets.symmetric(vertical: 2),
      child: Row(
        children: [
          Text('$star',
              style: const TextStyle(color: Colors.white70, fontSize: 11)),
          const SizedBox(width: 4),
          const Icon(Icons.star_rounded, size: 12, color: starColor),
          const SizedBox(width: 6),
          Expanded(
            child: ClipRRect(
              borderRadius: BorderRadius.circular(4),
              child: LinearProgressIndicator(
                value: fraction,
                minHeight: 6,
                backgroundColor: Colors.white12,
                valueColor: const AlwaysStoppedAnimation(starColor),
              ),
            ),
          ),
          const SizedBox(width: 6),
          SizedBox(
            width: 22,
            child: Text('$n',
                textAlign: TextAlign.end,
                style: const TextStyle(color: Colors.white60, fontSize: 11)),
          ),
        ],
      ),
    );
  }

    Future<void> _openForm(ReviewItem? mine) async {
    final changed = await showReviewForm(
      context,
      repository: _repo,
      courseId: widget.courseId,
      existing: mine,
      myNickname: _summary?.myNickname,
    );
    if (changed == true) _load();
  }

  /// دکمهٔ ثبت نظر، یا پیام «درس را نگذرانده‌اید» برای NONE
  Widget _buildActionArea(ReviewSummary s) {
    if (!widget.canContribute) {
      return Container(
        padding: const EdgeInsets.all(12),
        decoration: BoxDecoration(
          color: Colors.white.withOpacity(0.05),
          borderRadius: BorderRadius.circular(12),
        ),
        child: const Row(
          children: [
            Icon(Icons.lock_outline_rounded, size: 18, color: Colors.white54),
            SizedBox(width: 8),
            Expanded(
              child: Text(
                'برای ثبت نظر باید درس را گذرانده یا اخذ کرده باشید.',
                style: TextStyle(color: Colors.white70, fontSize: 12),
              ),
            ),
          ],
        ),
      );
    }

    final mine = s.myReview;
    return SizedBox(
      width: double.infinity,
      child: OutlinedButton.icon(
        onPressed: () => _openForm(mine),
        icon: const Icon(Icons.rate_review_outlined, size: 18),
        label: Text(mine == null ? 'ثبت نظر' : 'ویرایش نظر من'),
      ),
    );
  }

  Widget _buildReviewTile(ReviewItem r) {
    return Container(
      margin: const EdgeInsets.only(bottom: 10),
      padding: const EdgeInsets.all(14),
      decoration: BoxDecoration(
        color: cardColor,
        borderRadius: BorderRadius.circular(14),
        border: Border.all(
          color: r.mine
              ? primaryBlue.withOpacity(0.7)
              : Colors.white.withOpacity(0.06),
        ),
      ),
      child: Column(
        crossAxisAlignment: CrossAxisAlignment.start,
        children: [
          Row(
            children: [
              _Stars(value: r.rating, size: 14),
              const SizedBox(width: 8),
              if (r.displayName.isNotEmpty)
                Text(r.displayName,
                    style: const TextStyle(
                        color: Colors.white70,
                        fontSize: 11,
                        fontWeight: FontWeight.bold)),
              if (r.mine) ...[
                const SizedBox(width: 6),
                const Text('(شما)',
                    style: TextStyle(color: Color(0xFF60A5FA), fontSize: 11)),
              ],
              // نام واقعی؛ فقط برای ADMIN از بک پر می‌شود
              if (r.authorName != null &&
                  r.authorName!.isNotEmpty &&
                  r.authorName != r.displayName) ...[
                const SizedBox(width: 6),
                Text('[${r.authorName!}]',
                    style: const TextStyle(color: Colors.white38, fontSize: 10)),
              ],
              const Spacer(),
              if (r.createdAt != null)
                Text(_formatDate(r.createdAt!),
                    style: const TextStyle(
                        color: Colors.white38, fontSize: 10)),
            ],
          ),
          if (r.comment.isNotEmpty) ...[
            const SizedBox(height: 8),
            Text(r.comment,
                style: const TextStyle(
                    color: Colors.white, fontSize: 12, height: 1.6)),
          ],
        ],
      ),
    );
  }

  String _formatDate(DateTime d) =>
      '${d.year}/${d.month.toString().padLeft(2, '0')}/${d.day.toString().padLeft(2, '0')}';
}

class _Stars extends StatelessWidget {
  const _Stars({required this.value, this.size = 16});

  final int value;
  final double size;

  @override
  Widget build(BuildContext context) {
    return Row(
      mainAxisSize: MainAxisSize.min,
      children: List.generate(
        5,
        (i) => Icon(
          i < value ? Icons.star_rounded : Icons.star_outline_rounded,
          size: size,
          color: const Color(0xFFFACC15),
        ),
      ),
    );
  }
}