package com.travelmate.service;

import com.travelmate.config.StorageProperties;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.mock.web.MockMultipartFile;

import java.nio.file.Files;
import java.nio.file.Path;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@DisplayName("FileStorageService & StorageProperties — Kho media storage/ tập trung")
class FileStorageServiceTest {

    @TempDir
    Path tempDir;

    private final FileStorageService fileStorageService = new FileStorageService();

    @Test
    @DisplayName("resolveStorageRoot('auto') tự trỏ ra thư mục storage ngoài mã nguồn")
    void resolveStorageRootTargetsWorkspaceStorageDirectory() {
        Path resolved = FileStorageService.resolveStorageRoot("auto");
        assertThat(resolved.getFileName().toString()).isEqualTo("storage");
    }

    @Test
    @DisplayName("Upload tệp vào public/rooms/uploads và private/partner-documents đúng cấu trúc URL /media/...")
    void storePublicAndPrivateFilesFollowStorageLayoutAndDeleteSafely() throws Exception {
        StorageProperties props = new StorageProperties(tempDir.toString());
        FileStorageService storage = new FileStorageService(props);

        MockMultipartFile roomImg = new MockMultipartFile(
                "imageFiles", "room.png", "image/png", new byte[]{(byte) 0x89, 0x50, 0x4E, 0x47});
        String roomUrl = storage.storeRoomImage(roomImg);
        assertThat(roomUrl).startsWith("/media/rooms/uploads/").endsWith(".png");
        String roomFileName = roomUrl.substring("/media/rooms/uploads/".length());
        assertThat(Files.exists(props.resolvePublicFile("rooms", "uploads", roomFileName))).isTrue();

        MockMultipartFile docPdf = new MockMultipartFile(
                "doc", "license.pdf", "application/pdf", "%PDF-1.4 demo".getBytes());
        String docUrl = storage.storePartnerDocument(docPdf);
        assertThat(docUrl).startsWith("/media/private/partner-documents/").endsWith(".pdf");
        String docFileName = docUrl.substring("/media/private/partner-documents/".length());
        assertThat(Files.exists(props.resolvePrivateFile("partner-documents", docFileName))).isTrue();

        // Demo images must never be deleted by deleteFileIfManagedUpload
        Path demoFile = props.resolvePublicFile("rooms", "demo", "sample.jpg");
        Files.createDirectories(demoFile.getParent());
        Files.writeString(demoFile, "demo-bytes");
        storage.deleteFileIfManagedUpload("/media/rooms/demo/sample.jpg");
        assertThat(Files.exists(demoFile)).isTrue();

        // Managed uploads can be deleted safely
        storage.deleteFileIfManagedUpload(roomUrl);
        storage.deleteFileIfManagedUpload(docUrl);
        assertThat(Files.exists(props.resolvePublicFile("rooms", "uploads", roomFileName))).isFalse();
        assertThat(Files.exists(props.resolvePrivateFile("partner-documents", docFileName))).isFalse();
    }

    @Test
    @DisplayName("Chặn Path Traversal trên StorageProperties")
    void storagePropertiesBlocksPathTraversal() {
        StorageProperties props = new StorageProperties(tempDir.toString());
        assertThatThrownBy(() -> props.resolvePublicFile("rooms", "demo", "../secret.txt"))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> props.resolvePrivateFile("avatars", "..\\secret.jpg"))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> props.resolvePublicFile("unknown", "demo", "x.jpg"))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    @DisplayName("Upload .pdf/.exe/.jsp làm ảnh phòng → bị chặn trước khi lưu")
    void storeRoomImageRejectsUnsupportedFileExtension() {
        MockMultipartFile pdf = new MockMultipartFile(
                "imageFiles", "room.pdf", "application/pdf", "fake".getBytes());

        assertThatThrownBy(() -> fileStorageService.storeRoomImage(pdf))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Chỉ hỗ trợ JPG, PNG, WEBP");

        MockMultipartFile jsp = new MockMultipartFile(
                "imageFiles", "shell.jsp", "image/jpeg", "fake".getBytes());
        assertThatThrownBy(() -> fileStorageService.storeRoomImage(jsp))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    @DisplayName("Upload đuôi .jpg nhưng nội dung không phải ảnh → bị chặn")
    void storeRoomImageRejectsMismatchedContentType() {
        MockMultipartFile fakeJpg = new MockMultipartFile(
                "imageFiles", "room.jpg", "application/pdf", "fake".getBytes());

        assertThatThrownBy(() -> fileStorageService.storeRoomImage(fakeJpg))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("không khớp nội dung file");
    }

    @Test
    @DisplayName("Upload ảnh quá 10MB → bị chặn")
    void storeRoomImageRejectsOversizedFile() {
        MockMultipartFile bigImage = new MockMultipartFile(
                "imageFiles", "room.jpg", "image/jpeg", new byte[10 * 1024 * 1024 + 1]);

        assertThatThrownBy(() -> fileStorageService.storeRoomImage(bigImage))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("vượt quá 10MB");
    }
}
