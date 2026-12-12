/// وضعیت دسترسی کاربر نسبت به یک درس (طبق قواعد اسپرینت ۳).
enum AccessStatus {
  passed,   // گذرانده
  current,  // ثبت‌نام شده (ترم جاری)
  none;     // هیچ‌کدام

  /// آیا کاربر اجازهٔ آپلود جزوه / ثبت نظر / نوشتن در تالار دارد؟
  /// (امنیت واقعی با بک‌اند است؛ این فقط برای نمایش UI است.)
  bool get canContribute => this != AccessStatus.none;

  static AccessStatus? tryParse(dynamic value) {
    switch (value?.toString().toUpperCase()) {
      case 'PASSED':
        return AccessStatus.passed;
      case 'CURRENT':
        return AccessStatus.current;
      case 'NONE':
        return AccessStatus.none;
      default:
        return null;
    }
  }
}

class Course {
  final int id;
  final String code;         // کد درس مثل 110711306
  final String title;        // عنوان فارسی
  final String englishTitle;
  final String description;
  final int units;
  final String type;         // تخصصی | پایه | عمومی
  final String instructor;
  final bool isEnrolled;

  /// وضعیت دسترسی کاربر به این درس (از بک‌اند).
  final AccessStatus accessStatus;

  const Course({
    required this.id,
    required this.code,
    required this.title,
    required this.englishTitle,
    required this.description,
    required this.units,
    required this.type,
    required this.instructor,
    this.isEnrolled = false,
    this.accessStatus = AccessStatus.none,
  });

  factory Course.fromJson(Map<String, dynamic> json) {
    final enrolled = json['enrolled'] ?? json['isEnrolled'] ?? false;

    return Course(
      id: (json['id'] as num?)?.toInt() ?? 0,
      code: json['code'] ?? '',
      title: json['title'] ?? '',
      englishTitle: json['englishTitle'] ?? '',
      description: json['description'] ?? '',
      units: (json['units'] as num?)?.toInt() ?? 0,
      type: json['type'] ?? 'تخصصی',
      instructor: json['instructor'] ?? '',
      isEnrolled: enrolled,
      // اگر بک accessStatus را فرستاد همان؛ وگرنه موقتاً از enrolled حدس بزن.
      accessStatus: AccessStatus.tryParse(json['accessStatus']) ??
          (enrolled == true ? AccessStatus.current : AccessStatus.none),
    );
  }
}