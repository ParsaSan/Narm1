import '../../../core/network/api_exception.dart';
import 'review_models.dart';
import '../../../core/network/api_client.dart';

/// منبع داده نظرها. فعلاً Mock؛ بعد از تأیید آرام، یک پیاده‌سازی
/// ApiReviewRepository (با ApiClient) کنارش می‌نویسیم.
abstract class ReviewRepository {
  Future<ReviewSummary> fetch(int courseId);

  /// ثبت نظر جدید یا ویرایش نظر قبلی خود کاربر.
  /// اگر [nickname] پر باشد، اسم مستعار کاربر (برای همهٔ نظرهایش) عوض می‌شود.
  Future<void> submit(
    int courseId, {
    required int rating,
    required String comment,
    required bool useRealName,
    String? nickname,
  });

  Future<void> deleteMine(int courseId);
}

class MockReviewRepository implements ReviewRepository {
  static final Map<int, List<ReviewItem>> _store = {};
  static int _nextId = 100;

  // اسم مستعار مشترک بین همهٔ نظرهای کاربر
  static String? _nickname;
  static const String _realName = 'سارا احمدی';

  List<ReviewItem> _listFor(int courseId) => _store.putIfAbsent(courseId, () {
        final now = DateTime.now();
        return [
          ReviewItem(id: 1, rating: 5, comment: 'تدریس عالی و منظم بود.', displayName: 'دانشجوی ورودی ۱۴۰۱', createdAt: now.subtract(const Duration(days: 3))),
          ReviewItem(id: 2, rating: 4, comment: 'محتوا خوب بود ولی تکالیف کمی سنگین بود.', displayName: 'ستاره', createdAt: now.subtract(const Duration(days: 10))),
          ReviewItem(id: 3, rating: 4, comment: 'پاسخگوی سؤال‌ها بود.', displayName: 'علی رضایی', useRealName: true, createdAt: now.subtract(const Duration(days: 20))),
          ReviewItem(id: 4, rating: 2, comment: 'امتحان با تدریس هماهنگ نبود.', displayName: 'ناشناس', createdAt: now.subtract(const Duration(days: 40))),
        ];
      });

  Future<void> _delay() => Future.delayed(const Duration(milliseconds: 400));

  @override
  Future<ReviewSummary> fetch(int courseId) async {
    await _delay();
    final raw = _listFor(courseId);

    // نام نظر خود کاربر همیشه از روی اسم فعلی ساخته می‌شود
    final list = raw.map((r) {
      if (!r.mine) return r;
      return ReviewItem(
        id: r.id,
        rating: r.rating,
        comment: r.comment,
        createdAt: r.createdAt,
        mine: true,
        useRealName: r.useRealName,
        displayName: r.useRealName ? _realName : (_nickname ?? 'ناشناس'),
      );
    }).toList();

    final dist = <int, int>{for (var s = 1; s <= 5; s++) s: 0};
    var sum = 0;
    for (final r in list) {
      dist[r.rating] = (dist[r.rating] ?? 0) + 1;
      sum += r.rating;
    }
    return ReviewSummary(
      instructorId: 1,
      instructorName: 'استاد نمونه',
      average: list.isEmpty ? 0 : sum / list.length,
      count: list.length,
      distribution: dist,
      reviews: list,
      myNickname: _nickname,
    );
  }

  @override
  Future<void> submit(
    int courseId, {
    required int rating,
    required String comment,
    required bool useRealName,
    String? nickname,
  }) async {
    await _delay();
    final nick = nickname?.trim() ?? '';
    if (!useRealName && nick.isEmpty && (_nickname ?? '').isEmpty) {
      throw const ApiException('اسم مستعار را وارد کنید.', statusCode: 400);
    }
    if (nick.isNotEmpty) _nickname = nick;

    final list = _listFor(courseId);
    final i = list.indexWhere((r) => r.mine);
    final item = ReviewItem(
      id: i >= 0 ? list[i].id : _nextId++,
      rating: rating,
      comment: comment,
      createdAt: DateTime.now(),
      mine: true,
      useRealName: useRealName,
    );
    if (i >= 0) {
      list[i] = item;
    } else {
      list.insert(0, item);
    }
  }

  @override
  Future<void> deleteMine(int courseId) async {
    await _delay();
    _listFor(courseId).removeWhere((r) => r.mine);
  }
}

class ApiReviewRepository implements ReviewRepository {
  ApiReviewRepository({ApiClient? client}) : _api = client ?? ApiClient();

  final ApiClient _api;

  String _path(int courseId) => '/courses/$courseId/reviews';

  @override
  Future<ReviewSummary> fetch(int courseId) async {
    final json = await _api.get(_path(courseId));
    return ReviewSummary.fromJson(json);
  }

  @override
  Future<void> submit(
    int courseId, {
    required int rating,
    required String comment,
    required bool useRealName,
    String? nickname,
  }) async {
    final body = <String, dynamic>{
      'rating': rating,
      'comment': comment,
      'useRealName': useRealName,
      if (nickname != null && nickname.isNotEmpty) 'nickname': nickname,
    };
    // آرام: POST برای نظر جدید، PUT برای ویرایش
    final existing = (await fetch(courseId)).myReview;
    if (existing == null) {
      await _api.post(_path(courseId), body);
    } else {
      await _api.put(_path(courseId), body);
    }
  }

  @override
  Future<void> deleteMine(int courseId) => _api.delete(_path(courseId));
}