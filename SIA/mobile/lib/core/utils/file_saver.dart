import 'file_saver_stub.dart'
if (dart.library.js_interop) 'file_saver_web.dart'
if (dart.library.io) 'file_saver_io.dart' as impl;

/// ساخت نام فایل امن با پسوند درست برای ذخیره روی گوشی یا مرورگر
String buildSafeFileName(String title, String format) {
  final cleanedTitle = title
      .trim()
      .replaceAll(RegExp(r'[\\/:*?"<>|]'), '_')
      .replaceAll(RegExp(r'\s+'), '_');
  final baseName = cleanedTitle.isEmpty ? 'resource' : cleanedTitle;
  final cleanExt = format.trim().toLowerCase().replaceAll('.', '');

  if (cleanExt.isEmpty) return baseName;
  if (baseName.toLowerCase().endsWith('.$cleanExt')) return baseName;
  return '$baseName.$cleanExt';
}

/// ذخیره بایت‌های دانلودشده روی دستگاه و باز کردن خودکار آن
Future<String> saveAndOpenFile({
  required List<int> bytes,
  required String fileName,
}) {
  return impl.saveAndOpenFileImpl(bytes: bytes, fileName: fileName);
}