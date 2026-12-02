
package ir.pgu.resource.service;

import jakarta.annotation.PostConstruct;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.UrlResource;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.Locale;
import java.util.UUID;

@Service
@Slf4j
public class FileStorageService {

    @Value("${app.upload.dir:uploads/resources}")
    private String uploadDir;

    private Path rootLocation;

    @PostConstruct
    public void init() {
        try {
            rootLocation = Paths.get(uploadDir)
                    .toAbsolutePath()
                    .normalize();

            Files.createDirectories(rootLocation);

        } catch (IOException e) {
            throw new IllegalStateException(
                    "Could not initialize file storage directory",
                    e
            );
        }
    }

    public String storeFile(MultipartFile file) {

        if (file == null || file.isEmpty()) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "فایل ارسالی خالی است."
            );
        }

        String originalFilename = file.getOriginalFilename();

        if (originalFilename == null || originalFilename.isBlank()) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "نام فایل معتبر نیست."
            );
        }

        int dotIndex = originalFilename.lastIndexOf('.');

        if (dotIndex <= 0 || dotIndex == originalFilename.length() - 1) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "فایل باید پسوند معتبر داشته باشد."
            );
        }

        String extension = originalFilename
                .substring(dotIndex)
                .toLowerCase(Locale.ROOT);

        String storedFilename = UUID.randomUUID() + extension;

        Path targetLocation = resolveSafePath(storedFilename);

        try (InputStream inputStream = file.getInputStream()) {

            Files.copy(inputStream, targetLocation);

            return storedFilename;

        } catch (IOException e) {
            log.error("Could not store file", e);

            throw new ResponseStatusException(
                    HttpStatus.INTERNAL_SERVER_ERROR,
                    "خطا در ذخیره فایل."
            );
        }
    }

    public org.springframework.core.io.Resource loadFileAsResource(
            String fileName
    ) {
        Path filePath = resolveSafePath(fileName);

        try {
            org.springframework.core.io.Resource resource =
                    new UrlResource(filePath.toUri());

            if (resource.exists()
                    && resource.isReadable()
                    && Files.isRegularFile(filePath)) {

                return resource;
            }

            throw new ResponseStatusException(
                    HttpStatus.NOT_FOUND,
                    "فایل پیدا نشد."
            );

        } catch (IOException e) {
            log.error("Could not load file: {}", fileName, e);

            throw new ResponseStatusException(
                    HttpStatus.NOT_FOUND,
                    "فایل پیدا نشد."
            );
        }
    }

    public void deleteFile(String fileName) {

        Path filePath = resolveSafePath(fileName);

        try {
            Files.deleteIfExists(filePath);

        } catch (IOException e) {
            log.error("Could not delete file: {}", fileName, e);

            throw new ResponseStatusException(
                    HttpStatus.INTERNAL_SERVER_ERROR,
                    "خطا در حذف فایل."
            );
        }
    }

    private Path resolveSafePath(String fileName) {

        if (fileName == null
                || fileName.isBlank()
                || fileName.contains("/")
                || fileName.contains("\\")) {

            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Invalid file path."
            );
        }

        Path filePath = rootLocation
                .resolve(fileName)
                .normalize();

        if (!filePath.startsWith(rootLocation)
                || !rootLocation.equals(filePath.getParent())) {

            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Invalid file path."
            );
        }

        return filePath;
    }
}
