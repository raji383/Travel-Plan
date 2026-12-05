package travel_plan.travel.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.InOrder;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.web.multipart.MultipartFile;

import travel_plan.travel.dto.response.MediaResponse;
import travel_plan.travel.exceptions.ApiException;
import travel_plan.travel.model.Media;
import travel_plan.travel.model.Travel;
import travel_plan.travel.repository.MediaRepository;
import travel_plan.travel.repository.TravelRepository;

@ExtendWith(MockitoExtension.class)
class MediaServiceTest {

    @Mock
    private MediaUploadService mediaUploadService;

    @Mock
    private MediaRepository mediaRepository;

    @Mock
    private TravelRepository travelRepository;

    @InjectMocks
    private MediaService mediaService;

    @Test
    void createReturnsUrlAndCloudinaryPublicIdTogether() throws Exception {
        UUID travelId = UUID.randomUUID();
        UUID mediaId = UUID.randomUUID();
        Travel travel = new Travel();
        MockMultipartFile file = new MockMultipartFile(
                "media", "image.jpg", "image/jpeg", new byte[] { 1 });
        when(travelRepository.findById(travelId)).thenReturn(Optional.of(travel));
        when(mediaRepository.countByTravelId(travelId)).thenReturn(0L);
        when(mediaUploadService.uploadFile(file)).thenReturn(
                new MediaUploadService.UploadResult("https://example.com/image.jpg", "travel/photos/image"));
        when(mediaRepository.save(any(Media.class))).thenAnswer(invocation -> {
            Media media = invocation.getArgument(0);
            media.setId(mediaId);
            return media;
        });

        List<MediaResponse> response = mediaService.create(List.of(file), travelId);

        assertThat(response).containsExactly(new MediaResponse(
                mediaId,
                "https://example.com/image.jpg",
                "travel/photos/image"));
    }

    @Test
    void deleteUsesCloudinaryPublicIdAndReturnsMediaDetails() {
        UUID mediaId = UUID.randomUUID();
        String publicId = "travel/photos/image";
        Media media = new Media();
        media.setId(mediaId);
        media.setImageUrl("https://example.com/image.jpg");
        media.setPublicId(publicId);
        when(mediaRepository.findByPublicId(publicId)).thenReturn(Optional.of(media));

        MediaResponse response = mediaService.deleteImageByPublicId(publicId);

        assertThat(response).isEqualTo(new MediaResponse(
                mediaId,
                "https://example.com/image.jpg",
                publicId));
        InOrder deletionOrder = inOrder(mediaUploadService, mediaRepository);
        deletionOrder.verify(mediaUploadService).deleteFile(publicId);
        deletionOrder.verify(mediaRepository).delete(media);
    }

    @Test
    void deleteKeepsDatabaseRecordWhenCloudinaryDeleteFails() {
        String publicId = "travel/photos/image";
        Media media = new Media();
        media.setPublicId(publicId);
        when(mediaRepository.findByPublicId(publicId)).thenReturn(Optional.of(media));
        doThrow(new IllegalStateException("Cloudinary unavailable"))
                .when(mediaUploadService).deleteFile(publicId);

        assertThatThrownBy(
                () -> mediaService.deleteImageByPublicId(publicId))
                .isInstanceOf(IllegalStateException.class);
        verify(mediaRepository, never()).delete(any(Media.class));
    }

    @Test
    void createRejectsMissingInputsAndExcessFilesBeforeAccessingRepositories() {
        UUID travelId = UUID.randomUUID();
        MultipartFile file = new MockMultipartFile("media", "image.png", "image/png", new byte[] { 1 });
        List<MultipartFile> sixFiles = List.of(file, file, file, file, file, file);

        assertThatThrownBy(() -> mediaService.create(null, travelId)).isInstanceOf(ApiException.class);
        assertThatThrownBy(() -> mediaService.create(List.of(), travelId)).isInstanceOf(ApiException.class);
        assertThatThrownBy(() -> mediaService.create(List.of(file), null)).isInstanceOf(ApiException.class);
        assertThatThrownBy(() -> mediaService.create(sixFiles, travelId)).isInstanceOf(ApiException.class);
        verifyNoInteractions(travelRepository, mediaRepository, mediaUploadService);
    }

    @Test
    void createRejectsUnknownTravelAndUploadsThatWouldExceedImageLimit() {
        UUID travelId = UUID.randomUUID();
        var file = new MockMultipartFile("media", "image.png", "image/png", new byte[] { 1 });
        when(travelRepository.findById(travelId)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> mediaService.create(List.of(file), travelId))
                .isInstanceOf(ApiException.class);

        when(travelRepository.findById(travelId)).thenReturn(Optional.of(new Travel()));
        when(mediaRepository.countByTravelId(travelId)).thenReturn(5L);
        assertThatThrownBy(() -> mediaService.create(List.of(file), travelId))
                .isInstanceOf(ApiException.class)
                .hasMessageContaining("You can upload only 0 more");
    }

    @Test
    void createCleansUpEarlierUploadsWhenLaterFileIsEmpty() throws Exception {
        UUID travelId = UUID.randomUUID();
        var travel = new Travel();
        MultipartFile firstFile = new MockMultipartFile("media", "first.png", "image/png", new byte[] { 1 });
        MultipartFile emptyFile = new MockMultipartFile("media", "empty.png", "image/png", new byte[0]);
        when(travelRepository.findById(travelId)).thenReturn(Optional.of(travel));
        when(mediaRepository.countByTravelId(travelId)).thenReturn(0L);
        when(mediaUploadService.uploadFile(firstFile)).thenReturn(
                new MediaUploadService.UploadResult("https://example.com/first.png", "first"));
        when(mediaRepository.save(any(Media.class))).thenAnswer(invocation -> invocation.getArgument(0));
        doThrow(new IllegalStateException("Cleanup unavailable"))
                .when(mediaUploadService).deleteOrphanedFiles(List.of("first"));

        assertThatThrownBy(() -> mediaService.create(List.of(firstFile, emptyFile), travelId))
                .isInstanceOf(ApiException.class)
                .hasMessageContaining("Uploaded file cannot be empty");
        verify(mediaUploadService).deleteOrphanedFiles(List.of("first"));
    }

    @Test
    void createConvertsUnexpectedUploadFailuresToBadRequests() throws Exception {
        UUID travelId = UUID.randomUUID();
        MultipartFile file = new MockMultipartFile("media", "image.png", "image/png", new byte[] { 1 });
        when(travelRepository.findById(travelId)).thenReturn(Optional.of(new Travel()));
        when(mediaRepository.countByTravelId(travelId)).thenReturn(0L);
        when(mediaUploadService.uploadFile(file)).thenThrow(new IllegalStateException("Upload failed"));

        assertThatThrownBy(() -> mediaService.create(List.of(file), travelId))
                .isInstanceOf(ApiException.class)
                .hasMessageContaining("Media upload failed");
    }

    @Test
    void getImagesAndImageReportMissingIdsAndMapStoredMedia() {
        UUID id = UUID.randomUUID();
        Media media = new Media();
        media.setId(id);
        media.setImageUrl("https://example.com/image.jpg");
        media.setPublicId("image");
        when(mediaRepository.findById(id)).thenReturn(Optional.of(media));
        when(mediaRepository.findByTravelId(id)).thenReturn(List.of(media));

        assertThat(mediaService.getImage(id)).isEqualTo(
                new MediaResponse(id, "https://example.com/image.jpg", "image"));
        assertThat(mediaService.getImages(id)).containsExactly(
                new MediaResponse(id, "https://example.com/image.jpg", "image"));
        assertThatThrownBy(() -> mediaService.getImage(null)).isInstanceOf(ApiException.class);
        assertThatThrownBy(() -> mediaService.getImage(UUID.randomUUID())).isInstanceOf(ApiException.class);
        assertThatThrownBy(() -> mediaService.getImages(null)).isInstanceOf(ApiException.class);
    }

    @Test
    void deleteRejectsBlankPublicIdsAndUnknownImages() {
        assertThatThrownBy(() -> mediaService.deleteImageByPublicId(null)).isInstanceOf(ApiException.class);
        assertThatThrownBy(() -> mediaService.deleteImageByPublicId("  ")).isInstanceOf(ApiException.class);
        when(mediaRepository.findByPublicId("missing")).thenReturn(Optional.empty());
        assertThatThrownBy(() -> mediaService.deleteImageByPublicId("missing")).isInstanceOf(ApiException.class);
    }
}
