typedef TermGrade = ({String label, double gpa});

class DashboardStatsModel {
  const DashboardStatsModel({this.currentTerm, this.currentTermUnits,
      this.currentTermCoursesCount, this.passedUnits, this.totalGpa, this.terms = const []});
  final int? currentTerm, currentTermCoursesCount;
  final num? currentTermUnits;
  final num? passedUnits;
  final double? totalGpa;
  final List<TermGrade> terms;

  static num? _number(Object? raw) {
    final n = num.tryParse(raw?.toString() ?? '');
    return n != null && n.isFinite && n >= 0 ? n : null;
  }

  static int? _integer(Object? raw) {
    final n = _number(raw);
    return n != null && n == n.toInt() ? n.toInt() : null;
  }

  static double? _grade(Object? raw) {
    final n = _number(raw);
    return n != null && n <= 20 ? n.toDouble() : null;
  }

  // Legacy DTO: passedUnits and pastTermGpas (numbers with no term IDs).
  // Provisional: totalGpa, termGpas: [{termName, termCode, gpa}].
  factory DashboardStatsModel.fromJson(Map<String, dynamic> json) {
    final rows = json['termGpas'] ?? json['pastTermGpas'];
    final terms = <TermGrade>[];
    if (rows is List) {
      for (var i = 0; i < rows.length; i++) {
        final row = rows[i];
        final grade = _grade(row is Map ? row['gpa'] : row);
        if (grade == null) continue;
        final name = row is Map ? row['termName']?.toString().trim() : null;
        final code = row is Map ? row['termCode']?.toString().trim() : null;
        final label = [name, code].whereType<String>().where((s) => s.isNotEmpty)
            .join(' • ');
        terms.add((label: label.isEmpty ? 'ردیف ${i + 1}' : label, gpa: grade));
      }
    }
    return DashboardStatsModel(
      currentTerm: _integer(json['currentTerm']),
      currentTermUnits: _number(json['currentTermUnits']),
      currentTermCoursesCount: _integer(json['currentTermCoursesCount']),
      passedUnits: _number(json['passedUnits']),
      totalGpa: _grade(json['totalGpa'] ?? json['cumulativeGpa']),
      terms: terms,
    );
  }
}

// مدل بنر
class BannerModel {
  final int id;
  final String title;
  final String subtitle;
  final String imageUrl;

  BannerModel({
    required this.id,
    required this.title,
    required this.subtitle,
    required this.imageUrl,
  });

  factory BannerModel.fromJson(Map<String, dynamic> json) {
    return BannerModel(
      id: json['id'] ?? 0,
      title: json['title'] ?? '',
      subtitle: json['subtitle'] ?? '',
      imageUrl: json['imageUrl'] ?? '',
    );
  }
}

// مدل دروس اخیراً بازدیدشده
class RecentCourseModel {
  final int id;
  final String title;
  final String instructor;

  RecentCourseModel({
    required this.id,
    required this.title,
    required this.instructor,
  });

  factory RecentCourseModel.fromJson(Map<String, dynamic> json) {
    return RecentCourseModel(
      id: json['courseId'] as int,
      title: json['title'] ?? '',
      instructor: json['instructor'] ?? '',
    );
  }
}