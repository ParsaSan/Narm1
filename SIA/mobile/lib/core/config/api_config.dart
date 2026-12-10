class ApiConfig {
  ApiConfig._();

  static const baseUrl = String.fromEnvironment(
    'API_BASE_URL',
    defaultValue: 'http://localhost:8080/api',
  );

  static const loginPath = '/auth/login';

  static const tokenField = 'token';
  static const resourcesPath = '/resources';
  static const eligibleCoursesPath = '/courses/eligible-for-upload';
  static const dashboardPath = '/dashboard';
  static const coursesPath = '/courses';
  static const threadsPath = '/threads';
  static const reportsPath = '/reports';
  static const adminReportsPath = '/admin/reports';

  // محدودیت‌های آپلود جزوه (هماهنگ با سقف ۱۰ مگابایت بک‌اند)
  static const maxFileBytes = 10 * 1024 * 1024;
  static const allowedFileExtensions = ['pdf', 'docx', 'zip', 'png', 'jpg', 'jpeg'];

  static const timeout = Duration(seconds: 10);
  static const uploadTimeout = Duration(minutes: 10);
}