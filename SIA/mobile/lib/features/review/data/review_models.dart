class ReviewItem {
  const ReviewItem({
    required this.id,
    required this.rating,
    required this.comment,
    this.createdAt,
    this.mine = false,
    this.displayName = '',
    this.useRealName = false,
    this.authorName,
  });

  final int id;
  final int rating; // ۱ تا ۵
  final String comment;
  final DateTime? createdAt;
  final bool mine; // نظر خود کاربر

  /// نامی که به همه نشان داده می‌شود (واقعی یا مستعار؛ بک تعیین می‌کند)
  final String displayName;

  /// کاربر موقع ثبت نظر، اسم واقعی را انتخاب کرده یا مستعار
  final bool useRealName;

  /// نام واقعی؛ فقط برای ADMIN پر می‌شود
  final String? authorName;

  factory ReviewItem.fromJson(Map<String, dynamic> json) => ReviewItem(
        id: (json['id'] as num?)?.toInt() ?? 0,
        rating: (json['rating'] as num?)?.toInt() ?? 0,
        comment: (json['comment'] ?? '').toString(),
        createdAt: DateTime.tryParse((json['createdAt'] ?? '').toString()),
        mine: json['mine'] == true,
        displayName: (json['displayName'] ?? '').toString(),
        useRealName: json['useRealName'] == true,
        authorName: json['authorName']?.toString(),
      );
}

class ReviewSummary {
  const ReviewSummary({
    this.instructorId,
    required this.instructorName,
    required this.average,
    required this.count,
    required this.distribution,
    required this.reviews,
    this.myNickname,
  });

  final int? instructorId;
  final String instructorName;
  final double average;
  final int count;

  /// کلید: ستاره (۱ تا ۵)، مقدار: تعداد
  final Map<int, int> distribution;
  final List<ReviewItem> reviews;

  /// اسم مستعار فعلی کاربر (اگر قبلاً گذاشته باشد)
  final String? myNickname;

  /// نظر خود کاربر (اگر ثبت کرده باشد)
  ReviewItem? get myReview {
    for (final r in reviews) {
      if (r.mine) return r;
    }
    return null;
  }

  factory ReviewSummary.fromJson(Map<String, dynamic> json) {
    final dist = <int, int>{for (var s = 1; s <= 5; s++) s: 0};
    final rawDist = json['ratingDistribution'] ?? json['distribution'];
    if (rawDist is Map) {
      rawDist.forEach((k, v) {
        final star = int.tryParse(k.toString());
        if (star != null && star >= 1 && star <= 5) {
          dist[star] = (v as num?)?.toInt() ?? 0;
        }
      });
    }
    final rawReviews = json['reviews'];
    return ReviewSummary(
      instructorId: (json['instructorId'] as num?)?.toInt(),
      instructorName: (json['instructorName'] ?? '').toString(),
      average: ((json['averageRating'] ?? json['average']) as num?)?.toDouble() ?? 0,
      count: ((json['totalReviews'] ?? json['count']) as num?)?.toInt() ?? 0,
      distribution: dist,
      reviews: rawReviews is List
          ? rawReviews
              .whereType<Map<String, dynamic>>()
              .map(ReviewItem.fromJson)
              .toList()
          : const [],
      myNickname: json['myNickname']?.toString(),
    );
  }
}