package com.travelmate.service;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockMultipartFile;

import java.nio.file.Path;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@DisplayName("FileStorageService — Validate ảnh upload & đường dẫn runtime/uploads")
class FileStorageServiceTest {

    private final FileStorageService fileStorageService = new FileStorageService();

    @Test
    @DisplayName("resolveUploadRoot('auto') tự trỏ ra thư mục runtime/uploads ngoài mã nguồn")
    void resolveUploadRootTargetsRuntimeUploadsDirectory() {
        Path resolved = FileStorageService.resolveUploadRoot("auto");
        assertThat(resolved.getFileName().toString()).isEqualTo("uploads");
        assertThat(resolved.getParent().getFileName().toString()).isEqualTo("runtime");
    }

    @Test
    @DisplayName("Upload .pdf/.exe → bị chặn trước khi lưu")
    void storeRoomImageRejectsUnsupportedFileExtension() {
        MockMultipartFile pdf = new MockMultipartFile(
                "imageFiles", "room.pdf", "application/pdf", "fake".getBytes());

        assertThatThrownBy(() -> fileStorageService.storeRoomImage(pdf))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Chỉ hỗ trợ JPG, PNG, WEBP");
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
