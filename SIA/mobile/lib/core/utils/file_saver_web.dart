import 'dart:js_interop';
import 'dart:typed_data';

import 'package:web/web.dart' as web;

Future<String> saveAndOpenFileImpl({
  required List<int> bytes,
  required String fileName,
}) async {
  final uint8List = Uint8List.fromList(bytes);
  final blob = web.Blob(<web.BlobPart>[uint8List.toJS].toJS);
  final url = web.URL.createObjectURL(blob);

  final anchor = web.HTMLAnchorElement()
    ..href = url
    ..download = fileName
    ..style.display = 'none';

  web.document.body?.append(anchor);
  anchor.click();
  anchor.remove();
  web.URL.revokeObjectURL(url);

  return 'پوشه Downloads مرورگر ($fileName)';
}