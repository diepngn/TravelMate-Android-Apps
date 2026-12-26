package com.travelmate.controller;

import com.travelmate.config.StorageProperties;
import org.springframework.core.io.Resource;
import org.springframework.core.io.UrlResource;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import java.net.MalformedURLException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Locale;
import java.util.concurrent.TimeUnit;

/**
 * Phục vụ thống nhất toàn bộ tệp hình ảnh từ kho {@code storage/}:
 * - Công khai: {@code /media/{category}/{demo|uploads}/{filename}}
 * - Riêng tư: {@code /media/private/{avatars|partner-documents|attachments}/{filename}}
 * - Tương thích ngược: {@code /uploads/{category}/{filename}}
 */
@RestController
public class MediaController {

    private final StorageProperties storageProperties;

    public MediaController(StorageProperties storageProperties) {
        this.storageProperties = storageProperties;
    }

    @GetMapping("/media/{category}/{bucket}/{filename:.+}")
    public ResponseEntity<Resource> servePublicMedia(
            @PathVariable String category,
            @PathVariable String bucket,
            @PathVariable String filename) {
        if (!StorageProperties.PUBLIC_CATEGORIES.contains(category)
                || !StorageProperties.PUBLIC_BUCKETS.contains(bucket)) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND);
        }
        Path file = safeResolvePublic(category, bucket, filename);
        return buildFileResponse(file, true);
    }

    @GetMapping("/media/private/{bucket}/{filename:.+}")
    public ResponseEntity<Resource> servePrivateMedia(
            @PathVariable String bucket,
            @PathVariable String filename,
            Authentication authentication) {
        if (!isAuthenticated(authentication)) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Yêu cầu đăng nhập để truy cập tệp riêng tư.");
        }
        if ("partner-documents".equals(bucket) || "attachments".equals(bucket)) {
            boolean allowed = authentication.getAuthorities().stream()
                    .anyMatch(a -> "ROLE_PARTNER".equals(a.getAuthority()) || "ROLE_ADMIN".equals(a.getAuthority()));
            if (!allowed) {
                throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Không có quyền truy cập tài liệu đối tác.");
            }
        } else if (!"avatars".equals(bucket)) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND);
        }

        Path file = safeResolvePrivate(bucket, filename);
        return buildFileResponse(file, false);
    }

    @GetMapping("/uploads/{category}/{filename:.+}")
    public ResponseEntity<Resource> serveLegacyUpload(
            @PathVariable String category,
            @PathVariable String filename,
            Authentication authentication) {
        if ("avatars".equals(category)) {
            return servePrivateMedia("avatars", filename, authentication);
        }
        if (!StorageProperties.PUBLIC_CATEGORIES.contains(category)) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND);
        }
        Path file = safeResolvePublic(category, "uploads", filename);
        return buildFileResponse(file, true);
    }

    private Path safeResolvePublic(String category, String bucket, String filename) {
        try {
            return storageProperties.resolvePublicFile(category, bucket, filename);
        } catch (IllegalArgumentException ex) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND);
        }
    }

    private Path safeResolvePrivate(String bucket, String filename) {
        try {
            return storageProperties.resolvePrivateFile(bucket, filename);
        } catch (IllegalArgumentException ex) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND);
        }
    }

    private boolean isAuthenticated(Authentication authentication) {
        return authentication != null
                && authentication.isAuthenticated()
                && !(authentication instanceof AnonymousAuthenticationToken);
    }

    private ResponseEntity<Resource> buildFileResponse(Path file, boolean publicCache) {
        if (file == null || !Files.exists(file) || !Files.isRegularFile(file)) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND);
        }
        try {
            Resource resource = new UrlResource(file.toUri());
            if (!resource.exists() || !resource.isReadable()) {
                throw new ResponseStatusException(HttpStatus.NOT_FOUND);
            }
            MediaType mediaType = resolveMediaType(file.getFileName().toString());
            CacheControl cache = publicCache
                    ? CacheControl.maxAge(7, TimeUnit.DAYS).cachePublic()
                    : CacheControl.noStore();

            return ResponseEntity.ok()
                    .contentType(mediaType)
                    .cacheControl(cache)
                    .header("X-Content-Type-Options", "nosniff")
                    .header(HttpHeaders.CONTENT_DISPOSITION, "inline; filename=\"" + file.getFileName() + "\"")
                    .body(resource);
        } catch (MalformedURLException ex) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND);
        }
    }

    private MediaType resolveMediaType(String filename) {
        String lower = filename.toLowerCase(Locale.ROOT);
        if (lower.endsWith(".jpg") || lower.endsWith(".jpeg")) return MediaType.IMAGE_JPEG;
        if (lower.endsWith(".png")) return MediaType.IMAGE_PNG;
        if (lower.endsWith(".webp")) return MediaType.parseMediaType("image/webp");
        if (lower.endsWith(".gif")) return MediaType.IMAGE_GIF;
        if (lower.endsWith(".pdf")) return MediaType.APPLICATION_PDF;
        return MediaType.APPLICATION_OCTET_STREAM;
    }
}
