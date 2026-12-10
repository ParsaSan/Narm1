import 'package:flutter/material.dart';

import '../../../../core/theme/app_colors.dart';
import '../../../../core/utils/persian_digits.dart';
import '../../data/forum_models.dart';

class ForumPostTile extends StatelessWidget {
  const ForumPostTile({
    super.key,
    required this.post,
    required this.canReply,
    required this.onReply,
    required this.onReport,
    this.onDelete,
  });

  final ForumPostItem post;
  final bool canReply;
  final VoidCallback onReply;
  final VoidCallback onReport;
  final VoidCallback? onDelete;

  @override
  Widget build(BuildContext context) {
    final isAdminAuthor = post.authorRole.toUpperCase() == 'ADMIN';

    return Container(
      padding: const EdgeInsets.all(14),
      decoration: BoxDecoration(
        color: AppColors.surface,
        borderRadius: BorderRadius.circular(14),
        border: Border.all(
          color: post.mine
              ? AppColors.primaryLight.withValues(alpha: 0.35)
              : AppColors.outline.withValues(alpha: 0.55),
        ),
      ),
      child: Column(
        crossAxisAlignment: CrossAxisAlignment.start,
        children: [
          // هدر نویسنده و زمان
          Row(
            children: [
              CircleAvatar(
                radius: 15,
                backgroundColor: isAdminAuthor
                    ? AppColors.logoGold.withValues(alpha: 0.2)
                    : AppColors.tagBg,
                child: Text(
                  post.authorName.trim().isNotEmpty
                      ? post.authorName.trim().substring(0, 1)
                      : 'ک',
                  style: TextStyle(
                    fontSize: 12,
                    fontWeight: FontWeight.bold,
                    color: isAdminAuthor
                        ? AppColors.logoGold
                        : AppColors.primaryLight,
                  ),
                ),
              ),
              const SizedBox(width: 8),
              Expanded(
                child: Row(
                  children: [
                    Flexible(
                      child: Text(
                        post.authorName,
                        overflow: TextOverflow.ellipsis,
                        style: const TextStyle(
                          fontSize: 13,
                          fontWeight: FontWeight.w700,
                          color: AppColors.textPrimary,
                        ),
                      ),
                    ),
                    if (isAdminAuthor) ...[
                      const SizedBox(width: 6),
                      Container(
                        padding: const EdgeInsets.symmetric(
                          horizontal: 6,
                          vertical: 2,
                        ),
                        decoration: BoxDecoration(
                          color: AppColors.badgeBg,
                          borderRadius: BorderRadius.circular(6),
                        ),
                        child: const Text(
                          'مدیر',
                          style: TextStyle(
                            fontSize: 10,
                            fontWeight: FontWeight.bold,
                            color: AppColors.badgeText,
                          ),
                        ),
                      ),
                    ],
                  ],
                ),
              ),
              if (post.createdAt != null)
                Text(
                  _formatDate(post.createdAt!),
                  style: const TextStyle(
                    fontSize: 10.5,
                    color: AppColors.textSecondary,
                  ),
                ),
            ],
          ),

          // باکس نقل‌قول پاسخ به پست دیگر
          if (post.parentPostId != null) ...[
            const SizedBox(height: 10),
            Container(
              width: double.infinity,
              padding: const EdgeInsets.symmetric(horizontal: 10, vertical: 8),
              decoration: BoxDecoration(
                color: AppColors.background.withValues(alpha: 0.7),
                borderRadius: BorderRadius.circular(10),
                border: const Border(
                  right: BorderSide(color: AppColors.accent, width: 3),
                ),
              ),
              child: Column(
                crossAxisAlignment: CrossAxisAlignment.start,
                children: [
                  Text(
                    'در پاسخ به ${post.parentAuthorName ?? 'کاربر'}:',
                    style: const TextStyle(
                      fontSize: 11,
                      fontWeight: FontWeight.w600,
                      color: AppColors.accent,
                    ),
                  ),
                  if (post.parentContentPreview != null &&
                      post.parentContentPreview!.isNotEmpty) ...[
                    const SizedBox(height: 2),
                    Text(
                      post.parentContentPreview!,
                      maxLines: 2,
                      overflow: TextOverflow.ellipsis,
                      style: const TextStyle(
                        fontSize: 11,
                        color: AppColors.textSecondary,
                      ),
                    ),
                  ],
                ],
              ),
            ),
          ],

          const SizedBox(height: 10),

          // متن پست
          Text(
            post.content,
            style: const TextStyle(
              fontSize: 13,
              height: 1.7,
              color: AppColors.textPrimary,
            ),
          ),

          const SizedBox(height: 8),
          const Divider(height: 1, color: AppColors.outline),
          const SizedBox(height: 4),

          // دکمه‌های عملیات: پاسخ / گزارش / حذف
          Row(
            children: [
              if (canReply)
                TextButton.icon(
                  onPressed: onReply,
                  style: TextButton.styleFrom(
                    padding: const EdgeInsets.symmetric(horizontal: 8),
                    minimumSize: const Size(0, 34),
                  ),
                  icon: const Icon(Icons.reply_rounded, size: 17),
                  label: const Text('پاسخ', style: TextStyle(fontSize: 12)),
                ),
              TextButton.icon(
                onPressed: onReport,
                style: TextButton.styleFrom(
                  foregroundColor: AppColors.textSecondary,
                  padding: const EdgeInsets.symmetric(horizontal: 8),
                  minimumSize: const Size(0, 34),
                ),
                icon: const Icon(Icons.flag_outlined, size: 16),
                label: const Text('گزارش', style: TextStyle(fontSize: 12)),
              ),
              const Spacer(),
              if (post.canDelete && onDelete != null)
                TextButton.icon(
                  onPressed: onDelete,
                  style: TextButton.styleFrom(
                    foregroundColor: AppColors.error,
                    padding: const EdgeInsets.symmetric(horizontal: 8),
                    minimumSize: const Size(0, 34),
                  ),
                  icon: const Icon(Icons.delete_outline_rounded, size: 17),
                  label: const Text('حذف', style: TextStyle(fontSize: 12)),
                ),
            ],
          ),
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