package com.travelmate.service;

import org.springframework.beans.factory.annotation.Value;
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
import java.nio.file.Paths;
import java.util.Map;
import java.util.UUID;

@Service
public class FileStorageService {
    private static final long MAX_IMAGE_SIZE_BYTES = 10L * 1024 * 1024;
    private static final long MAX_AVATAR_SIZE_BYTES = 5L * 1024 * 1024;
    private static final int AVATAR_OUTPUT_SIZE = 512;
    private static final Map<String, String> ALLOWED_IMAGE_TYPES = Map.of(
            ".jpg", "image/jpeg",
            ".jpeg", "image/jpeg",
            ".png", "image/png",
            ".webp", "image/webp"
    );

    @Value("${travelmate.upload-dir:uploads}")
    private String uploadDir = "uploads";

    private Path getBaseUploadPath() {
        return Paths.get(uploadDir).toAbsolutePath().normalize();
    }

    private Path resolveUploadDir(String subDir) throws IOException {
        Path dir = getBaseUploadPath().resolve(subDir).normalize();
        Files.createDirectories(dir);
        return dir;
    }

    private String extractExtension(String originalName) {
        if (originalName != null && originalName.contains(".")) {
            return originalName.substring(originalName.lastIndexOf(".")).toLowerCase();
        }
        return "";
    }

    private void validateImageFile(MultipartFile file, long maxBytes) {
        if (file == null || file.isEmpty()) {
            throw new IllegalArgumentException("Vui lòng chọn file ảnh hợp lệ.");
        }
        if (file.getSize() > maxBytes) {
            long mb = Math.max(1L, maxBytes / (1024L * 1024L));
            throw new IllegalArgumentException("Ảnh vượt quá " + mb + "MB. Vui lòng chọn ảnh nhỏ hơn.");
        }
        String extension = extractExtension(file.getOriginalFilename());
        String expectedContentType = ALLOWED_IMAGE_TYPES.get(extension);
        if (expectedContentType == null) {
            throw new IllegalArgumentException("Chỉ hỗ trợ JPG, PNG, WEBP.");
        }
        String actualContentType = file.getContentType();
        if (actualContentType == null || !actualContentType.equalsIgnoreCase(expectedContentType)) {
            throw new IllegalArgumentException("Định dạng ảnh không khớp nội dung file. Vui lòng chọn JPG, PNG hoặc WEBP hợp lệ.");
        }
    }

    public String storeThumbnail(MultipartFile file) throws IOException {
        if (file == null || file.isEmpty()) return null;

        validateImageFile(file, MAX_IMAGE_SIZE_BYTES);
        String extension = extractExtension(file.getOriginalFilename());

        String fileName = UUID.randomUUID() + extension;
        Path uploadPath = resolveUploadDir("accommodations");
        file.transferTo(java.util.Objects.requireNonNull(uploadPath.resolve(fileName).toFile()));
        return "/uploads/accommodations/" + fileName;
    }

    /**
     * Lưu ảnh đại diện người dùng:
     * - Kiểm tra MIME, phần mở rộng và giải mã pixel thực tế.
     * - Cắt vuông trung tâm + thu phóng chuẩn 512x512, ghi lại thành JPEG thuần
     *   để loại bỏ hoàn toàn metadata EXIF/GPS gốc.
     */
    public String storeAvatar(MultipartFile file) throws IOException {
        if (file == null || file.isEmpty()) return null;

        validateImageFile(file, MAX_AVATAR_SIZE_BYTES);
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
        Path avatarDir = resolveUploadDir("avatars");
        Path destination = avatarDir.resolve(fileName);
        if (!ImageIO.write(output, "jpg", destination.toFile())) {
            throw new IOException("Không thể ghi file ảnh đại diện.");
        }
        return "/uploads/avatars/" + fileName;
    }

    public void deleteFileIfManagedUpload(String publicUrl) {
        if (publicUrl == null || !publicUrl.startsWith("/uploads/")) {
            return;
        }
        String relative = publicUrl.substring("/uploads/".length()).replace('\\', '/');
        if (relative.isBlank() || relative.contains("..")) {
            return;
        }
        Path base = getBaseUploadPath();
        Path target = base.resolve(relative).normalize();
        if (target.startsWith(base)) {
            try {
                Files.deleteIfExists(target);
            } catch (IOException ignored) {
            }
        }
    }

    public String storeRoomImage(MultipartFile file) throws IOException {
        if (file == null || file.isEmpty()) return null;

        validateImageFile(file, MAX_IMAGE_SIZE_BYTES);
        String extension = extractExtension(file.getOriginalFilename());

        String fileName = UUID.randomUUID() + extension;
        Path uploadPath = resolveUploadDir("rooms");
        file.transferTo(java.util.Objects.requireNonNull(uploadPath.resolve(fileName).toFile()));
        return "/uploads/rooms/" + fileName;
    }

    public String storeVoucherImage(MultipartFile file) throws IOException {
        if (file == null || file.isEmpty()) return null;

        validateImageFile(file, MAX_IMAGE_SIZE_BYTES);
        String extension = extractExtension(file.getOriginalFilename());

        String fileName = UUID.randomUUID() + extension;
        Path uploadPath = resolveUploadDir("vouchers");
        file.transferTo(java.util.Objects.requireNonNull(uploadPath.resolve(fileName).toFile()));
        return "/uploads/vouchers/" + fileName;
    }
}
