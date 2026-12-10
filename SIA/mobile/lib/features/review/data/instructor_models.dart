class InstructorItem {
  const InstructorItem({
    required this.id,
    required this.name,
    required this.average,
    required this.count,
    this.courses = const [],
  });

  final int id;
  final String name;
  final double average;
  final int count;

  /// عنوان درس‌هایی که این استاد تدریس می‌کند (اختیاری)
  final List<String> courses;

  factory InstructorItem.fromJson(Map<String, dynamic> json) {
    final rawCourses = json['courses'];
    return InstructorItem(
      id: (json['id'] as num?)?.toInt() ?? 0,
      name: (json['name'] ?? '').toString(),
      average: (json['average'] as num?)?.toDouble() ?? 0,
      count: (json['count'] as num?)?.toInt() ?? 0,
      courses: rawCourses is List
          ? rawCourses
              .whereType<Map<String, dynamic>>()
              .map((c) => (c['title'] ?? '').toString())
              .where((t) => t.isNotEmpty)
              .toList()
          : const [],
    );
  }
}