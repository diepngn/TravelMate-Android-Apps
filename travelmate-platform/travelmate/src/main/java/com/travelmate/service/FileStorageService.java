package com.travelmate.service;

import com.travelmate.config.StorageProperties;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import javax.imageio.ImageIO;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Dịch vụ lưu trữ tệp tập trung vào {@code storage/}:
 * - Ảnh công khai upload mới: {@code storage/public/<category>/uploads/} -> {@code /media/<category>/uploads/<uuid>.<ext>}
 * - Tệp riêng tư: {@code storage/private/{avatars,partner-documents,attachments}/} -> {@code /media/private/<bucket>/<uuid>.<ext>}
 * - Xử lý tạm: {@code storage/temp/}
 */
@Service
public class FileStorageService {
    private static final long MAX_IMAGE_SIZE_BYTES = 10L * 1024 * 1024;
    private static final long MAX_AVATAR_SIZE_BYTES = 5L * 1024 * 1024;
    private static final long MAX_DOCUMENT_SIZE_BYTES = 10L * 1024 * 1024;
    private static final int AVATAR_OUTPUT_SIZE = 512;

    private static final Map<String, String> ALLOWED_IMAGE_TYPES = Map.of(
            ".jpg", "image/jpeg",
            ".jpeg", "image/jpeg",
            ".png", "image/png",
            ".webp", "image/webp"
    );

    private static final Map<String, String> ALLOWED_DOCUMENT_TYPES = Map.of(
            ".jpg", "image/jpeg",
            ".jpeg", "image/jpeg",
            ".png", "image/png",
            ".webp", "image/webp",
            ".pdf", "application/pdf"
    );

    private static final Set<String> DANGEROUS_EXTENSIONS = Set.of(
            ".exe", ".bat", ".cmd", ".ps1", ".sh", ".jsp", ".jspx", ".php", ".js", ".html", ".htm", ".svg", ".jar", ".dll"
    );

    private final StorageProperties storageProperties;

    public FileStorageService() {
        this(new StorageProperties("auto"));
    }

    @Autowired
    public FileStorageService(StorageProperties storageProperties) {
        this.storageProperties = storageProperties;
    }

    /**
     * Giữ helper tương thích cho các unit test kiểm tra resolution đường dẫn.
     */
    public static Path resolveStorageRoot(String configuredDir) {
        return StorageProperties.resolveStorageRoot(configuredDir);
    }

    private Path resolvePublicUploadDir(String category) throws IOException {
        Path dir = storageProperties.resolvePublicBucketDir(category, "uploads");
        Files.createDirectories(dir);
        return dir;
    }

    private Path resolvePrivateDir(String bucket) throws IOException {
        Path dir = storageProperties.resolvePrivateBucketDir(bucket);
        Files.createDirectories(dir);
        return dir;
    }

    private String extractExtension(String originalName) {
        if (originalName != null && originalName.contains(".")) {
            return originalName.substring(originalName.lastIndexOf(".")).toLowerCase();
        }
        return "";
    }

    private void validateFile(MultipartFile file, long maxBytes, Map<String, String> allowedTypes, String allowedHint) {
        if (file == null || file.isEmpty()) {
            throw new IllegalArgumentException("Vui lòng chọn file ảnh hợp lệ.");
        }
        if (file.getSize() > maxBytes) {
            long mb = Math.max(1L, maxBytes / (1024L * 1024L));
            throw new IllegalArgumentException("Ảnh vượt quá " + mb + "MB. Vui lòng chọn ảnh nhỏ hơn.");
        }
        String extension = extractExtension(file.getOriginalFilename());
        if (DANGEROUS_EXTENSIONS.contains(extension)) {
            throw new IllegalArgumentException("Không cho phép tải lên tệp thực thi hoặc script.");
        }
        String expectedContentType = allowedTypes.get(extension);
        if (expectedContentType == null) {
            throw new IllegalArgumentException(allowedHint);
        }
        String actualContentType = file.getContentType();
        if (actualContentType == null || !actualContentType.equalsIgnoreCase(expectedContentType)) {
            throw new IllegalArgumentException("Định dạng ảnh không khớp nội dung file. Vui lòng chọn JPG, PNG hoặc WEBP hợp lệ.");
        }
    }

    private String storePublicImage(MultipartFile file, String category) throws IOException {
        if (file == null || file.isEmpty()) return null;

        validateFile(file, MAX_IMAGE_SIZE_BYTES, ALLOWED_IMAGE_TYPES, "Chỉ hỗ trợ JPG, PNG, WEBP.");
        String extension = extractExtension(file.getOriginalFilename());

        String fileName = UUID.randomUUID() + extension;
        Path uploadPath = resolvePublicUploadDir(category);
        Path target = uploadPath.resolve(fileName).normalize();
        if (!target.startsWith(uploadPath)) {
            throw new IllegalArgumentException("Đường dẫn lưu tệp không hợp lệ.");
        }
        file.transferTo(java.util.Objects.requireNonNull(target.toFile()));
        return "/media/" + category + "/uploads/" + fileName;
    }

    public String storeThumbnail(MultipartFile file) throws IOException {
        return storePublicImage(file, "accommodations");
    }

    public String storeRoomImage(MultipartFile file) throws IOException {
        return storePublicImage(file, "rooms");
    }

    public String storeVoucherImage(MultipartFile file) throws IOException {
        return storePublicImage(file, "vouchers");
    }

    public String storeTourImage(MultipartFile file) throws IOException {
        return storePublicImage(file, "tours");
    }

    public String storeDestinationImage(MultipartFile file) throws IOException {
        return storePublicImage(file, "destinations");
    }

    public String storeTravelPostImage(MultipartFile file) throws IOException {
        return storePublicImage(file, "travel-posts");
    }

    /**
     * Lưu ảnh đại diện người dùng vào vùng riêng tư ({@code storage/private/avatars/}):
     * - Kiểm tra MIME, phần mở rộng và giải mã pixel thực tế.
     * - Cắt vuông trung tâm + thu phóng chuẩn 512x512, ghi qua temp sang JPEG thuần
     *   để loại bỏ hoàn toàn metadata EXIF/GPS gốc.
     */
    public String storeAvatar(MultipartFile file) throws IOException {
        if (file == null || file.isEmpty()) return null;

        validateFile(file, MAX_AVATAR_SIZE_BYTES, ALLOWED_IMAGE_TYPES, "Chỉ hỗ trợ JPG, PNG, WEBP.");
        byte[] rawBytes = file.getBytes();
        BufferedImage decoded = ImageIO.read(new ByteArrayInputStream(rawBytes));
        if (decoded == null || decoded.getWidth() <= 0 || decoded.getHeight() <= 0) {
            throw new IllegalArgumentException("Nội dung file không phải ảnh hợp lệ.");
        }

        int srcW = decoded.getWidth();
        int srcH = decoded.getHeight();
        int square = Math.min(srcW, srcH);
        int cropX = (srcW - square) / 2;
        int cropY = (srcH - square) / 2;
        int targetSize = Math.min(AVATAR_OUTPUT_SIZE, Math.max(128, square));

        BufferedImage output = new BufferedImage(targetSize, targetSize, BufferedImage.TYPE_INT_RGB);
        Graphics2D g2d = output.createGraphics();
        try {
            g2d.setColor(Color.WHITE);
            g2d.fillRect(0, 0, targetSize, targetSize);
            g2d.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC);
            g2d.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);
            g2d.drawImage(
                    decoded,
                    0, 0, targetSize, targetSize,
                    cropX, cropY, cropX + square, cropY + square,
                    null
            );
        } finally {
            g2d.dispose();
        }

        String fileName = UUID.randomUUID() + ".jpg";
        Path tempRoot = storageProperties.getTempRoot();
        Files.createDirectories(tempRoot);
        Path tempFile = tempRoot.resolve("avatar-" + fileName);
        Path avatarDir = resolvePrivateDir("avatars");
        Path destination = avatarDir.resolve(fileName).normalize();
        try {
            if (!ImageIO.write(output, "jpg", tempFile.toFile())) {
                throw new IOException("Không thể ghi file ảnh đại diện.");
            }
            Files.move(tempFile, destination);
        } finally {
            Files.deleteIfExists(tempFile);
        }
        return "/media/private/avatars/" + fileName;
    }

    public String storePartnerDocument(MultipartFile file) throws IOException {
        return storePrivateFile(file, "partner-documents");
    }

    public String storeAttachment(MultipartFile file) throws IOException {
        return storePrivateFile(file, "attachments");
    }

    private String storePrivateFile(MultipartFile file, String bucket) throws IOException {
        if (file == null || file.isEmpty()) return null;

        validateFile(file, MAX_DOCUMENT_SIZE_BYTES, ALLOWED_DOCUMENT_TYPES, "Chỉ hỗ trợ JPG, PNG, WEBP hoặc PDF.");
        String extension = extractExtension(file.getOriginalFilename());
        String fileName = UUID.randomUUID() + extension;
        Path dir = resolvePrivateDir(bucket);
        Path target = dir.resolve(fileName).normalize();
        if (!target.startsWith(dir)) {
            throw new IllegalArgumentException("Đường dẫn lưu tệp riêng tư không hợp lệ.");
        }
        file.transferTo(java.util.Objects.requireNonNull(target.toFile()));
        return "/media/private/" + bucket + "/" + fileName;
    }

    /**
     * Chỉ xóa tệp upload phát sinh do hệ thống quản lý; tuyệt đối không xóa ảnh mẫu {@code demo/}.
     */
    public void deleteFileIfManagedUpload(String publicUrl) {
        if (publicUrl == null || publicUrl.isBlank()) {
            return;
        }
        String normalized = publicUrl.trim().replace('\\', '/');
        try {
            if (normalized.startsWith("/media/private/")) {
                String rest = normalized.substring("/media/private/".length());
                String[] parts = rest.split("/", 2);
                if (parts.length == 2) {
                    Path target = storageProperties.resolvePrivateFile(parts[0], parts[1]);
                    Files.deleteIfExists(target);
                }
                return;
            }
            if (normalized.startsWith("/media/")) {
                String rest = normalized.substring("/media/".length());
                String[] parts = rest.split("/", 3);
                if (parts.length == 3 && "uploads".equals(parts[1])) {
                    Path target = storageProperties.resolvePublicFile(parts[0], "uploads", parts[2]);
                    Files.deleteIfExists(target);
                }
                return;
            }
            if (normalized.startsWith("/uploads/")) {
                String rest = normalized.substring("/uploads/".length());
                String[] parts = rest.split("/", 2);
                if (parts.length == 2) {
                    Path target = "avatars".equals(parts[0])
                            ? storageProperties.resolvePrivateFile("avatars", parts[1])
                            : storageProperties.resolvePublicFile(parts[0], "uploads", parts[1]);
                    Files.deleteIfExists(target);
                }
            }
        } catch (IllegalArgumentException | IOException ignored) {
        }
    }
}
