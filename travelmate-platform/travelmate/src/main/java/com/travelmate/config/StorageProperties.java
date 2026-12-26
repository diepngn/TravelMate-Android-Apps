package com.travelmate.config;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.Set;
import java.util.regex.Pattern;

/**
 * Quản lý đường dẫn gốc tới kho lưu trữ tập trung {@code storage/}:
 * - {@code storage/public/<category>/{demo,uploads}/}
 * - {@code storage/private/{avatars,partner-documents,attachments}/}
 * - {@code storage/temp/}
 */
@Component
public class StorageProperties {

    public static final Set<String> PUBLIC_CATEGORIES = Set.of(
            "accommodations",
            "rooms",
            "tours",
            "destinations",
            "vouchers",
            "amenities",
            "banners",
            "travel-posts"
    );

    public static final Set<String> PUBLIC_BUCKETS = Set.of("demo", "uploads");
    public static final Set<String> PRIVATE_BUCKETS = Set.of("avatars", "partner-documents", "attachments");
    private static final Pattern SAFE_SEGMENT_PATTERN = Pattern.compile("^[a-zA-Z0-9._-]+$");

    @Value("${travelmate.storage-dir:${TRAVELMATE_STORAGE_DIR:auto}}")
    private String storageDir = "auto";

    public StorageProperties() {
    }

    public StorageProperties(String storageDir) {
        this.storageDir = storageDir;
    }

    public String getStorageDir() {
        return storageDir;
    }

    public void setStorageDir(String storageDir) {
        this.storageDir = storageDir;
    }

    /**
     * Resolve đường dẫn tuyệt đối tới thư mục {@code storage/} dùng chung toàn hệ thống,
     * hoạt động nhất quán dù Backend được khởi chạy từ thư mục gốc workspace,
     * {@code travelmate-platform/} hay {@code travelmate-platform/travelmate/}.
     */
    public Path resolveStorageRoot() {
        return resolveStorageRoot(storageDir);
    }

    public static Path resolveStorageRoot(String configuredDir) {
        String trimmed = configuredDir == null ? "" : configuredDir.trim();
        if (!trimmed.isEmpty()
                && !"auto".equalsIgnoreCase(trimmed)
                && !"./storage".equals(trimmed)
                && !"storage".equals(trimmed)) {
            return Paths.get(trimmed).toAbsolutePath().normalize();
        }

        Path cwd = Paths.get("").toAbsolutePath().normalize();
        Path parent = cwd.getParent();
        Path grandParent = parent != null ? parent.getParent() : null;

        for (Path candidateBase : new Path[]{grandParent, parent, cwd}) {
            if (candidateBase == null) {
                continue;
            }
            Path storageCandidate = candidateBase.resolve("storage").normalize();
            if (Files.isDirectory(storageCandidate)) {
                return storageCandidate;
            }
            if (Files.exists(candidateBase.resolve("README_WORKSPACE.md"))
                    || Files.isDirectory(candidateBase.resolve("workspace-scripts"))) {
                return storageCandidate;
            }
        }
        return cwd.resolve("storage").normalize();
    }

    public Path getPublicRoot() {
        return resolveStorageRoot().resolve("public").normalize();
    }

    public Path getPrivateRoot() {
        return resolveStorageRoot().resolve("private").normalize();
    }

    public Path getTempRoot() {
        return resolveStorageRoot().resolve("temp").normalize();
    }

    public Path resolvePublicBucketDir(String category, String bucket) {
        validatePublicCategoryAndBucket(category, bucket);
        Path dir = getPublicRoot().resolve(category).resolve(bucket).normalize();
        if (!dir.startsWith(getPublicRoot())) {
            throw new IllegalArgumentException("Đường dẫn storage không hợp lệ.");
        }
        return dir;
    }

    public Path resolvePublicFile(String category, String bucket, String filename) {
        validateSafeFilename(filename);
        Path bucketDir = resolvePublicBucketDir(category, bucket);
        Path target = bucketDir.resolve(filename).normalize();
        if (!target.startsWith(bucketDir)) {
            throw new IllegalArgumentException("Đường dẫn tệp không hợp lệ.");
        }
        return target;
    }

    public Path resolvePrivateBucketDir(String bucket) {
        validatePrivateBucket(bucket);
        Path dir = getPrivateRoot().resolve(bucket).normalize();
        if (!dir.startsWith(getPrivateRoot())) {
            throw new IllegalArgumentException("Đường dẫn storage riêng tư không hợp lệ.");
        }
        return dir;
    }

    public Path resolvePrivateFile(String bucket, String filename) {
        validateSafeFilename(filename);
        Path bucketDir = resolvePrivateBucketDir(bucket);
        Path target = bucketDir.resolve(filename).normalize();
        if (!target.startsWith(bucketDir)) {
            throw new IllegalArgumentException("Đường dẫn tệp riêng tư không hợp lệ.");
        }
        return target;
    }

    public static void validatePublicCategoryAndBucket(String category, String bucket) {
        if (category == null || !PUBLIC_CATEGORIES.contains(category)) {
            throw new IllegalArgumentException("Nhóm media công khai không hợp lệ.");
        }
        if (bucket == null || !PUBLIC_BUCKETS.contains(bucket)) {
            throw new IllegalArgumentException("Thư mục lưu trữ không hợp lệ.");
        }
    }

    public static void validatePrivateBucket(String bucket) {
        if (bucket == null || !PRIVATE_BUCKETS.contains(bucket)) {
            throw new IllegalArgumentException("Nhóm media riêng tư không hợp lệ.");
        }
    }

    public static void validateSafeFilename(String filename) {
        if (filename == null || filename.isBlank()
                || filename.contains("..")
                || filename.contains("/")
                || filename.contains("\\")
                || !SAFE_SEGMENT_PATTERN.matcher(filename).matches()) {
            throw new IllegalArgumentException("Tên tệp không hợp lệ.");
        }
    }
}
