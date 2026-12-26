enum AccessStatus {
  current('ترم جاری'), passed('گذرانده'), failed('مردود'),
  none('اخذ نشده'), unknown('نامشخص');

  const AccessStatus(this.label);
  final String label;
  bool get canContribute => this == AccessStatus.current ||
      this == AccessStatus.passed || this == AccessStatus.failed;

  static AccessStatus? tryParse(dynamic value) {
    switch (value?.toString().toUpperCase()) {
      case 'PASSED':
        return AccessStatus.passed;
      case 'CURRENT':
        return AccessStatus.current;
      case 'FAILED':
        return AccessStatus.failed;
      case 'UNKNOWN':
        return AccessStatus.unknown;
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
  final int? units;
  final String groupNo, deliveryMode, scheduleText, term;
  final bool? accessible;
  bool get canContribute => accessible != false && accessStatus.canContribute;
  String get program => scheduleText.isNotEmpty ? scheduleText
      : ['مجازی', 'VIRTUAL', 'ONLINE'].contains(deliveryMode.toUpperCase())
          ? 'مجازی • زمان اعلام نشده' : 'برنامه ثبت نشده';
  String get summary => [
    'گروه ${groupNo.isEmpty ? "نامشخص" : groupNo}',
    units == null ? 'واحد نامشخص' : '$units واحد',
    if (term.isNotEmpty) 'ترم $term',
    if (deliveryMode.isNotEmpty) deliveryMode,
  ].join(' • ');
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
    this.groupNo = '', this.term = '', this.deliveryMode = '',
    this.scheduleText = '', this.accessible,
    this.isEnrolled = false,
    this.accessStatus = AccessStatus.none,
  });

  factory Course.fromJson(Map<String, dynamic> json) {
    final enrolled = json['enrolled'] ?? json['isEnrolled'] ?? false;

    String field(String key) => json[key]?.toString().trim() ?? '';
    final raw = json['academicStatus'] ?? json['accessStatus'] ?? json['status'];
    final status = AccessStatus.tryParse(raw) ??
        (raw == null && (json['enrolled'] ?? json['isEnrolled']) == false
            ? AccessStatus.none : AccessStatus.unknown);
    return Course(
      id: (json['id'] as num?)?.toInt() ?? 0,
      code: json['code'] ?? '',
      title: json['title'] ?? '',
      englishTitle: json['englishTitle'] ?? '',
      description: json['description'] ?? '',
      units: (json['units'] as num?)?.toInt(),
      type: json['type'] ?? 'تخصصی',
      instructor: field('instructorName').isEmpty ? field('instructor') : field('instructorName'),
      groupNo: field('groupNo'),
      term: field('term'),
      scheduleText: field('scheduleText'),
      deliveryMode: field('deliveryMode'),
      accessible: json['accessible'] as bool?,
      isEnrolled: enrolled == true,
      accessStatus: status,
    );
  }
}