import '../../../core/config/api_config.dart';

/// کاربر واردشده؛ مطابق AuthResponse.java بک‌اند.
class AppUser {
  const AppUser({
    required this.firstName,
    required this.lastName,
    required this.studentNumber,
    this.id,
    this.token = '',
    this.role = 'STUDENT',
  });

  final int? id;
  final String firstName;
  final String lastName;
  final String studentNumber;
  final String token;
  final String role;

  String get fullName => '$firstName $lastName'.trim();

  bool get isAdmin => role == 'ADMIN';
  bool get isStaff => role == 'STAFF' || role == 'ADMIN';

  factory AppUser.fromJson(Map<String, dynamic> json) => AppUser(
        id: (json['id'] as num?)?.toInt(),
        firstName: (json['firstName'] ?? '').toString(),
        lastName: (json['lastName'] ?? '').toString(),
        studentNumber: (json['studentNumber'] ?? '').toString(),
        token: (json[ApiConfig.tokenField] ?? '').toString(),
        role: (json['role'] ?? 'STUDENT').toString().toUpperCase(),
      );

  // demo همان مقدار پیش‌فرض STUDENT را می‌گیرد، تغییری لازم نیست
    static const demo = AppUser(
    id: 0,
    firstName: 'سارا',
    lastName: 'احمدی',
    studentNumber: '401123456',
  );
}
