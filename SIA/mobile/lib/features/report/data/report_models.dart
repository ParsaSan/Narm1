enum ReportTargetType {
  thread('THREAD', 'موضوع تالار'),
  post('POST', 'پست تالار'),
  review('REVIEW', 'نظر استاد');

  const ReportTargetType(this.apiValue, this.label);
  final String apiValue;
  final String label;

  static ReportTargetType fromApi(String? value) {
    return ReportTargetType.values.firstWhere(
      (e) => e.apiValue == (value ?? '').toUpperCase(),
      orElse: () => ReportTargetType.post,
    );
  }
}

enum ReportStatus {
  pending('PENDING', 'در انتظار بررسی'),
  resolved('RESOLVED', 'تایید و حذف محتوا'),
  rejected('REJECTED', 'رد شده');

  const ReportStatus(this.apiValue, this.label);
  final String apiValue;
  final String label;

  static ReportStatus fromApi(String? value) {
    return ReportStatus.values.firstWhere(
      (e) => e.apiValue == (value ?? '').toUpperCase(),
      orElse: () => ReportStatus.pending,
    );
  }
}

enum ReportAction {
  deleteContent('DELETE_CONTENT'),
  reject('REJECT');

  const ReportAction(this.apiValue);
  final String apiValue;
}

class ReportItem {
  const ReportItem({
    required this.id,
    required this.targetType,
    required this.targetId,
    required this.targetPreview,
    required this.targetAuthorName,
    required this.targetExists,
    required this.reporterId,
    required this.reporterName,
    required this.reason,
    required this.status,
    this.resolvedByName,
    this.resolutionNote,
    this.createdAt,
    this.resolvedAt,
  });

  final int id;
  final ReportTargetType targetType;
  final int targetId;
  final String targetPreview;
  final String? targetAuthorName;
  final bool targetExists;
  final int reporterId;
  final String reporterName;
  final String reason;
  final ReportStatus status;
  final String? resolvedByName;
  final String? resolutionNote;
  final DateTime? createdAt;
  final DateTime? resolvedAt;

  factory ReportItem.fromJson(Map<String, dynamic> json) {
    return ReportItem(
      id: (json['id'] as num?)?.toInt() ?? 0,
      targetType: ReportTargetType.fromApi(json['targetType']?.toString()),
      targetId: (json['targetId'] as num?)?.toInt() ?? 0,
      targetPreview: (json['targetPreview'] ?? '').toString(),
      targetAuthorName: json['targetAuthorName']?.toString(),
      targetExists: json['targetExists'] == true,
      reporterId: (json['reporterId'] as num?)?.toInt() ?? 0,
      reporterName: (json['reporterName'] ?? 'کاربر').toString(),
      reason: (json['reason'] ?? '').toString(),
      status: ReportStatus.fromApi(json['status']?.toString()),
      resolvedByName: json['resolvedByName']?.toString(),
      resolutionNote: json['resolutionNote']?.toString(),
      createdAt: json['createdAt'] != null
          ? DateTime.tryParse(json['createdAt'].toString())
          : null,
      resolvedAt: json['resolvedAt'] != null
          ? DateTime.tryParse(json['resolvedAt'].toString())
          : null,
    );
  }
}