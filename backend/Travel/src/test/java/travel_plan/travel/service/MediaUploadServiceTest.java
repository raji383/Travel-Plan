package travel_plan.travel.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyMap;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.io.IOException;
import java.util.Base64;
import java.util.List;
import java.util.Map;

import com.cloudinary.Cloudinary;
import com.cloudinary.Uploader;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.mock.web.MockMultipartFile;

import travel_plan.travel.exceptions.ApiException;

@ExtendWith(MockitoExtension.class)
class MediaUploadServiceTest {

    @Mock
    private Cloudinary cloudinary;
    @Mock
    private Uploader uploader;
    @InjectMocks
    private MediaUploadService mediaUploadService;

    @Test
    void uploadsRecognizedImageAndReturnsCloudinaryIdentifiers() throws Exception {
        MockMultipartFile file = new MockMultipartFile(
                "media", "image.png", "application/octet-stream", pngBytes());
        when(cloudinary.uploader()).thenReturn(uploader);
        when(uploader.upload(any(Object.class), anyMap()))
                .thenReturn(Map.of(
                        "secure_url", "https://example.com/image.png",
                        "public_id", "travel/image"));

        var result = mediaUploadService.uploadFile(file);

        assertThat(result.url()).isEqualTo("https://example.com/image.png");
        assertThat(result.publicId()).isEqualTo("travel/image");
        verify(uploader).upload(any(Object.class), anyMap());
    }

    @Test
    void rejectsNonImageFilesBeforeCallingCloudinary() {
        MockMultipartFile file = new MockMultipartFile(
                "media", "notes.txt", "text/plain", "not an image".getBytes());

        assertThatThrownBy(() -> mediaUploadService.uploadFile(file))
                .isInstanceOf(ApiException.class)
                .hasMessageContaining("Invalid media uploaded");
    }

    @Test
    void deletesOrphanedFilesAndPropagatesCloudinaryFailures() throws Exception {
        when(cloudinary.uploader()).thenReturn(uploader);
        when(uploader.destroy(eq("image-1"), anyMap())).thenReturn(Map.of("result", "ok"));
        mediaUploadService.deleteOrphanedFiles(List.of("image-1"));
        verify(uploader).destroy(eq("image-1"), anyMap());

        doThrow(new IOException("Cloudinary unavailable"))
                .when(uploader).destroy(eq("image-2"), anyMap());
        assertThatThrownBy(() -> mediaUploadService.deleteFile("image-2"))
                .isInstanceOf(RuntimeException.class)
                .hasMessageContaining("Failed to delete Cloudinary file")
                .hasCauseInstanceOf(IOException.class);
    }

    @Test
    void orphanCleanupFailureIncludesOriginalCause() throws Exception {
        when(cloudinary.uploader()).thenReturn(uploader);
        doThrow(new IOException("Cloudinary unavailable"))
                .when(uploader).destroy(eq("orphan"), anyMap());

        assertThatThrownBy(() -> mediaUploadService.deleteOrphanedFiles(List.of("orphan")))
                .isInstanceOf(RuntimeException.class)
                .hasMessageContaining("Failed to delete orphaned file")
                .hasCauseInstanceOf(IOException.class);
    }

    private byte[] pngBytes() {
        return Base64.getDecoder().decode(
                "iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAQAAAC1HAwCAAAAC0lEQVR42mP8/x8AAwMCAO+/l9kAAAAASUVORK5CYII=");
    }
}
