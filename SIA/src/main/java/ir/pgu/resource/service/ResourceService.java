
package ir.pgu.resource.service;

import ir.pgu.course.model.Course;
import ir.pgu.course.repository.CourseRepository;
import ir.pgu.course.service.CourseAccessService;
import ir.pgu.resource.dto.FileDownloadResult;
import ir.pgu.resource.dto.ResourceResponseDTO;
import ir.pgu.resource.model.Resource;
import ir.pgu.resource.model.Visibility;
import ir.pgu.resource.repository.ResourceRepository;
import ir.pgu.user.model.Role;
import ir.pgu.user.model.User;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Set;

@Service
@RequiredArgsConstructor
@Slf4j
public class ResourceService {

    private static final long MAX_FILE_SIZE = 100L * 1024 * 1024;

    private static final Set<String> ALLOWED_EXTENSIONS = Set.of(
            "pdf",
            "docx",
            "zip",
            "png",
            "jpg",
            "jpeg",
            "gif",
            "webp"
    );

    private final ResourceRepository resourceRepository;
    private final CourseRepository courseRepository;
    private final FileStorageService fileStorageService;
    private final CourseAccessService courseAccessService;

    @Transactional(readOnly = true)
    public List<ResourceResponseDTO> searchResources(
            String query,
            Long courseId,
            String fileType,
            User currentUser
    ) {
        if (currentUser == null || currentUser.getId() == null) {
            throw new ResponseStatusException(
                    HttpStatus.UNAUTHORIZED,
                    "احراز هویت الزامی است."
            );
        }

        Specification<Resource> spec = (root, criteriaQuery, cb) -> {

            List<jakarta.persistence.criteria.Predicate> predicates =
                    new ArrayList<>();

            jakarta.persistence.criteria.Predicate publicResources =
                    cb.equal(root.get("visibility"), Visibility.PUBLIC);

            jakarta.persistence.criteria.Predicate ownPrivateResources =
                    cb.and(
                            cb.equal(root.get("visibility"), Visibility.PRIVATE),
                            cb.equal(root.get("uploader").get("id"), currentUser.getId())
                    );

            predicates.add(
                    cb.or(publicResources, ownPrivateResources)
            );

            if (query != null && !query.isBlank()) {
                String searchTerm = "%" + query.trim().toLowerCase(Locale.ROOT) + "%";

                predicates.add(
                        cb.or(
                                cb.like(
                                        cb.lower(root.get("title")),
                                        searchTerm
                                ),
                                cb.like(
                                        cb.lower(root.get("description")),
                                        searchTerm
                                ),
                                cb.like(
                                        cb.lower(root.get("resourceType")),
                                        searchTerm
                                )
                        )
                );
            }

            if (courseId != null) {
                predicates.add(
                        cb.equal(root.get("course").get("id"), courseId)
                );
            }

            if (fileType != null && !fileType.isBlank()) {
                predicates.add(
                        cb.equal(
                                cb.lower(root.get("fileType")),
                                fileType.trim().toLowerCase(Locale.ROOT)
                        )
                );
            }

            return cb.and(predicates.toArray(
                    new jakarta.persistence.criteria.Predicate[0]
            ));
        };

        List<Resource> resources = resourceRepository.findAll(
                spec,
                Sort.by(Sort.Direction.DESC, "uploadedAt")
        );

        return resources.stream()
                .map(resource -> toDto(resource, currentUser))
                .toList();
    }

    @Transactional
    public ResourceResponseDTO uploadResource(
            MultipartFile file,
            String title,
            String description,
            Long courseId,
            boolean isPublic,
            User currentUser
    ) {
        if (currentUser == null || currentUser.getId() == null) {
            throw new ResponseStatusException(
                    HttpStatus.UNAUTHORIZED,
                    "احراز هویت الزامی است."
            );
        }

        if (file == null || file.isEmpty()) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "فایل ارسالی خالی است."
            );
        }

        if (title == null || title.isBlank()) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "عنوان منبع الزامی است."
            );
        }

        if (courseId == null) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "شناسه درس الزامی است."
            );
        }

        if (file.getSize() > MAX_FILE_SIZE) {
            throw new ResponseStatusException(
                    HttpStatus.PAYLOAD_TOO_LARGE,
                    "حجم فایل نباید بیشتر از ۱۰ مگابایت باشد."
            );
        }

        String originalFilename = file.getOriginalFilename();

        if (originalFilename == null || !originalFilename.contains(".")) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "فرمت فایل معتبر نیست."
            );
        }

        String extension = originalFilename
                .substring(originalFilename.lastIndexOf('.') + 1)
                .toLowerCase(Locale.ROOT);

        if (!ALLOWED_EXTENSIONS.contains(extension)) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "فرمت فایل مجاز نیست."
            );
        }

        Course course = courseRepository.findById(courseId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "درس موردنظر پیدا نشد."
                ));

        var accessResult = courseAccessService.checkAccess(
                currentUser,
                course
        );

        if (!accessResult.accessible()) {
            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN,
                    accessResult.lockedReason()
            );
        }

        String storedFilename = null;

        try {
            storedFilename = fileStorageService.storeFile(file);

            Resource resource = new Resource();

            resource.setCourse(course);
            resource.setUploader(currentUser);
            resource.setTitle(title.trim());
            resource.setDescription(
                    description == null || description.isBlank()
                            ? null
                            : description.trim()
            );
            resource.setFileUrl(storedFilename);
            resource.setFileType(extension);
            resource.setFileSize(file.getSize());
            resource.setVisibility(
                    isPublic ? Visibility.PUBLIC : Visibility.PRIVATE
            );
            resource.setFileValidated(false);

            Resource savedResource = resourceRepository.save(resource);

            return toDto(savedResource, currentUser);

        } catch (RuntimeException exception) {

            if (storedFilename != null) {
                try {
                    fileStorageService.deleteFile(storedFilename);
                } catch (RuntimeException cleanupException) {
                    exception.addSuppressed(cleanupException);
                    log.error(
                            "Could not delete uploaded file after upload failure: {}",
                            storedFilename,
                            cleanupException
                    );
                }
            }

            throw exception;
        }
    }

    @Transactional(readOnly = true)
    public FileDownloadResult downloadResource(
            Long resourceId,
            User currentUser
    ) {
        if (currentUser == null || currentUser.getId() == null) {
            throw new ResponseStatusException(
                    HttpStatus.UNAUTHORIZED,
                    "احراز هویت الزامی است."
            );
        }

        Resource resource = resourceRepository.findWithDetailsById(resourceId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "منبع موردنظر پیدا نشد."
                ));

        var accessResult = courseAccessService.checkAccess(
                currentUser,
                resource.getCourse()
        );

        if (!accessResult.accessible()) {
            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN,
                    accessResult.lockedReason()
            );
        }

        boolean isOwner = resource.getUploader()
                .getId()
                .equals(currentUser.getId());

        if (resource.getVisibility() == Visibility.PRIVATE && !isOwner) {
            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN,
                    "شما اجازه دانلود این فایل را ندارید."
            );
        }

        org.springframework.core.io.Resource file =
                fileStorageService.loadFileAsResource(resource.getFileUrl());

        String filename = buildDownloadFilename(resource);
        String contentType = resolveContentType(resource.getFileType());

        return new FileDownloadResult(
                file,
                filename,
                contentType,
                resource.getFileSize()
        );
    }

    @Transactional
    public void deleteResource(
            Long resourceId,
            User currentUser
    ) {
        if (currentUser == null || currentUser.getId() == null) {
            throw new ResponseStatusException(
                    HttpStatus.UNAUTHORIZED,
                    "احراز هویت الزامی است."
            );
        }

        Resource resource = resourceRepository.findWithDetailsById(resourceId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "منبع موردنظر پیدا نشد."
                ));

        boolean isOwner = resource.getUploader()
                .getId()
                .equals(currentUser.getId());

        boolean isAdmin = currentUser.getRole() == Role.ADMIN;

        if (!isOwner && !isAdmin) {
            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN,
                    "فقط آپلودکننده یا مدیر می‌تواند این منبع را حذف کند."
            );
        }

        String storedFilename = resource.getFileUrl();

        resourceRepository.delete(resource);

        try {
            fileStorageService.deleteFile(storedFilename);
        } catch (RuntimeException exception) {
            log.error(
                    "Could not delete resource file: {}",
                    storedFilename,
                    exception
            );
            throw exception;
        }
    }

    private ResourceResponseDTO toDto(
            Resource resource,
            User currentUser
    ) {
        User uploader = resource.getUploader();

        String first = uploader.getFirstName() == null
                ? ""
                : uploader.getFirstName();

        String last = uploader.getLastName() == null
                ? ""
                : uploader.getLastName();

        String uploaderName = (first + " " + last).trim();

        if (uploaderName.isEmpty()) {
            uploaderName = uploader.getStudentNumber();
        }

        boolean isOwner = currentUser != null
                && currentUser.getId() != null
                && uploader.getId().equals(currentUser.getId());

        return new ResourceResponseDTO(
                resource.getId(),
                resource.getCourse().getId(),
                resource.getCourse().getTitle(),
                uploader.getId(),
                uploaderName,
                resource.getTitle(),
                resource.getDescription(),
                resource.getResourceType(),
                resource.getFileType(),
                resource.getFileSize(),
                resource.getVisibility(),
                resource.isFileValidated(),
                resource.getUploadedAt(),
                isOwner
        );
    }

    private String buildDownloadFilename(Resource resource) {
        String title = resource.getTitle() == null
                ? "resource"
                : resource.getTitle().trim();

        title = title.replaceAll("[\\\\/:*?\"<>|]", "_");

        return title + "." + resource.getFileType();
    }

    private String resolveContentType(String fileType) {
        if (fileType == null) {
            return "application/octet-stream";
        }

        return switch (fileType.toLowerCase(Locale.ROOT)) {
            case "pdf" -> "application/pdf";
            case "docx" ->
                    "application/vnd.openxmlformats-officedocument.wordprocessingml.document";
            case "zip" -> "application/zip";
            case "png" -> "image/png";
            case "jpg", "jpeg" -> "image/jpeg";
            case "gif" -> "image/gif";
            case "webp" -> "image/webp";
            default -> "application/octet-stream";
        };
    }
}
