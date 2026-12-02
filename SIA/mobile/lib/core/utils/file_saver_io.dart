import 'dart:io';

import 'package:open_filex/open_filex.dart';
import 'package:path_provider/path_provider.dart';

Future<String> saveAndOpenFileImpl({
  required List<int> bytes,
  required String fileName,
}) async {
  if (Platform.isAndroid) {
    final publicDownloads = Directory('/storage/emulated/0/Download');
    if (await publicDownloads.exists()) {
      try {
        final file = File('${publicDownloads.path}/$fileName');
        await file.writeAsBytes(bytes, flush: true);
        await OpenFilex.open(file.path);
        return file.path;
      } catch (_) {
        // در صورت محدودیت دسترسی اندروید، در پوشه بیرونی برنامه ذخیره می‌شود
      }
    }
  }

  Directory? targetDir;
  if (Platform.isAndroid) {
    targetDir = await getExternalStorageDirectory();
  } else {
    targetDir = await getDownloadsDirectory();
  }
  targetDir ??= await getApplicationDocumentsDirectory();

  final filePath = '${targetDir.path}${Platform.pathSeparator}$fileName';
  final file = File(filePath);
  await file.writeAsBytes(bytes, flush: true);
  await OpenFilex.open(file.path);

  return file.path;
}