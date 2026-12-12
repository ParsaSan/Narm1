class InstructorItem {
  const InstructorItem({
    required this.id,
    required this.name,
    required this.average,
    required this.count,
    this.department = '',
    this.coursesCount = 0,
    this.courses = const [],
  });

  final int id;
  final String name;
  final double average;
  final int count;
  final String department;
  final int coursesCount;
  final List<String> courses;

  factory InstructorItem.fromJson(Map<String, dynamic> json) {
    final rawCourses = json['courses'];
    final titles = rawCourses is List
        ? rawCourses
            .whereType<Map<String, dynamic>>()
            .map((c) => (c['title'] ?? '').toString())
            .where((t) => t.isNotEmpty)
            .toList()
        : <String>[];

    return InstructorItem(
      id: (json['id'] as num?)?.toInt() ?? 0,
      name: (json['name'] ?? '').toString(),
      average:
          ((json['averageRating'] ?? json['average']) as num?)?.toDouble() ?? 0,
      count: ((json['reviewCount'] ?? json['count']) as num?)?.toInt() ?? 0,
      department: (json['department'] ?? '').toString(),
      coursesCount: (json['coursesCount'] as num?)?.toInt() ?? titles.length,
      courses: titles,
    );
  }
}