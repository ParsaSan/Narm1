class PagedResult<T> {
  const PagedResult({
    required this.content,
    required this.page,
    required this.size,
    required this.totalElements,
    required this.totalPages,
    required this.last,
  });

  final List<T> content;
  final int page;
  final int size;
  final int totalElements;
  final int totalPages;
  final bool last;

  factory PagedResult.fromJson(
    Map<String, dynamic> json,
    T Function(Map<String, dynamic>) itemFromJson,
  ) {
    final list = (json['content'] as List<dynamic>? ?? [])
        .map((e) => itemFromJson(e as Map<String, dynamic>))
        .toList();

    return PagedResult<T>(
      content: list,
      page: (json['page'] as num?)?.toInt() ?? 0,
      size: (json['size'] as num?)?.toInt() ?? 20,
      totalElements: (json['totalElements'] as num?)?.toInt() ?? list.length,
      totalPages: (json['totalPages'] as num?)?.toInt() ?? 1,
      last: json['last'] != false,
    );
  }
}

class ForumThreadItem {
  const ForumThreadItem({
    required this.id,
    required this.courseId,
    required this.courseTitle,
    required this.authorId,
    required this.authorName,
    required this.authorRole,
    required this.title,
    required this.content,
    required this.postsCount,
    required this.mine,
    required this.canDelete,
    this.createdAt,
    this.updatedAt,
  });

  final int id;
  final int courseId;
  final String courseTitle;
  final int authorId;
  final String authorName;
  final String authorRole;
  final String title;
  final String content;
  final int postsCount;
  final bool mine;
  final bool canDelete;
  final DateTime? createdAt;
  final DateTime? updatedAt;

  factory ForumThreadItem.fromJson(Map<String, dynamic> json) {
    return ForumThreadItem(
      id: (json['id'] as num?)?.toInt() ?? 0,
      courseId: (json['courseId'] as num?)?.toInt() ?? 0,
      courseTitle: (json['courseTitle'] ?? '').toString(),
      authorId: (json['authorId'] as num?)?.toInt() ?? 0,
      authorName: (json['authorName'] ?? 'کاربر').toString(),
      authorRole: (json['authorRole'] ?? 'STUDENT').toString(),
      title: (json['title'] ?? '').toString(),
      content: (json['content'] ?? '').toString(),
      postsCount: (json['postsCount'] as num?)?.toInt() ?? 0,
      mine: json['mine'] == true,
      canDelete: json['canDelete'] == true,
      createdAt: json['createdAt'] != null
          ? DateTime.tryParse(json['createdAt'].toString())
          : null,
      updatedAt: json['updatedAt'] != null
          ? DateTime.tryParse(json['updatedAt'].toString())
          : null,
    );
  }
}

class ForumPostItem {
  const ForumPostItem({
    required this.id,
    required this.threadId,
    required this.authorId,
    required this.authorName,
    required this.authorRole,
    required this.content,
    this.parentPostId,
    this.parentAuthorName,
    this.parentContentPreview,
    required this.mine,
    required this.canDelete,
    this.createdAt,
    this.updatedAt,
  });

  final int id;
  final int threadId;
  final int authorId;
  final String authorName;
  final String authorRole;
  final String content;
  final int? parentPostId;
  final String? parentAuthorName;
  final String? parentContentPreview;
  final bool mine;
  final bool canDelete;
  final DateTime? createdAt;
  final DateTime? updatedAt;

  factory ForumPostItem.fromJson(Map<String, dynamic> json) {
    return ForumPostItem(
      id: (json['id'] as num?)?.toInt() ?? 0,
      threadId: (json['threadId'] as num?)?.toInt() ?? 0,
      authorId: (json['authorId'] as num?)?.toInt() ?? 0,
      authorName: (json['authorName'] ?? 'کاربر').toString(),
      authorRole: (json['authorRole'] ?? 'STUDENT').toString(),
      content: (json['content'] ?? '').toString(),
      parentPostId: (json['parentPostId'] as num?)?.toInt(),
      parentAuthorName: json['parentAuthorName']?.toString(),
      parentContentPreview: json['parentContentPreview']?.toString(),
      mine: json['mine'] == true,
      canDelete: json['canDelete'] == true,
      createdAt: json['createdAt'] != null
          ? DateTime.tryParse(json['createdAt'].toString())
          : null,
      updatedAt: json['updatedAt'] != null
          ? DateTime.tryParse(json['updatedAt'].toString())
          : null,
    );
  }
}

class ForumThreadDetail {
  const ForumThreadDetail({
    required this.id,
    required this.courseId,
    required this.courseTitle,
    required this.authorId,
    required this.authorName,
    required this.authorRole,
    required this.title,
    required this.content,
    required this.postsCount,
    required this.mine,
    required this.canDelete,
    required this.posts,
    this.createdAt,
    this.updatedAt,
  });

  final int id;
  final int courseId;
  final String courseTitle;
  final int authorId;
  final String authorName;
  final String authorRole;
  final String title;
  final String content;
  final int postsCount;
  final bool mine;
  final bool canDelete;
  final PagedResult<ForumPostItem> posts;
  final DateTime? createdAt;
  final DateTime? updatedAt;

  factory ForumThreadDetail.fromJson(Map<String, dynamic> json) {
    return ForumThreadDetail(
      id: (json['id'] as num?)?.toInt() ?? 0,
      courseId: (json['courseId'] as num?)?.toInt() ?? 0,
      courseTitle: (json['courseTitle'] ?? '').toString(),
      authorId: (json['authorId'] as num?)?.toInt() ?? 0,
      authorName: (json['authorName'] ?? 'کاربر').toString(),
      authorRole: (json['authorRole'] ?? 'STUDENT').toString(),
      title: (json['title'] ?? '').toString(),
      content: (json['content'] ?? '').toString(),
      postsCount: (json['postsCount'] as num?)?.toInt() ?? 0,
      mine: json['mine'] == true,
      canDelete: json['canDelete'] == true,
      posts: PagedResult.fromJson(
        (json['posts'] as Map<String, dynamic>? ?? {}),
        ForumPostItem.fromJson,
      ),
      createdAt: json['createdAt'] != null
          ? DateTime.tryParse(json['createdAt'].toString())
          : null,
      updatedAt: json['updatedAt'] != null
          ? DateTime.tryParse(json['updatedAt'].toString())
          : null,
    );
  }
}