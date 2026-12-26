package travel_plan.travel.service;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import lombok.AllArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import travel_plan.travel.dto.response.MediaResponse;
import travel_plan.travel.exceptions.ApiException;
import travel_plan.travel.model.Media;
import travel_plan.travel.model.Travel;
import travel_plan.travel.repository.MediaRepository;
import travel_plan.travel.repository.TravelRepository;
import travel_plan.travel.service.MediaUploadService.UploadResult;
import travel_plan.travel.security.TravelOwnerAuthorization;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

@Service
@AllArgsConstructor
@Slf4j
public class MediaService {

    private static final int MAX_PRODUCT_IMAGES = 5;
    private final MediaUploadService mediaUploadService;
    private final MediaRepository mediaRepository;
    private final TravelRepository travelRepository;

    @Transactional
    public List<MediaResponse> create(
            List<MultipartFile> files,
            UUID travelId) {

        if (files == null || files.isEmpty()) {
            throw ApiException.badRequest("No media uploaded");
        }

        if (travelId == null) {
            throw ApiException.badRequest(
                    "Travel ID is required for travel images");
        }

        if (files.size() > MAX_PRODUCT_IMAGES) {
            throw ApiException.badRequest("Maximum 5 media files allowed");
        }

        Travel travel = travelRepository.findById(travelId)
                .orElseThrow(() -> ApiException.notFound("Travel not found"));
        TravelOwnerAuthorization.assertCanManage(travel);

        long existingImages = mediaRepository.countByTravelId(travelId);

        if (existingImages + files.size() > MAX_PRODUCT_IMAGES) {
            long remaining = MAX_PRODUCT_IMAGES - existingImages;

            throw ApiException.badRequest(
                    "Maximum 5 media files allowed. " +
                            "You can upload only " +
                            Math.max(remaining, 0) +
                            " more image(s)");
        }

        List<String> uploadedPublicIds = new ArrayList<>();
        List<MediaResponse> uploadedMedia = new ArrayList<>();

        try {
            for (MultipartFile file : files) {
                validateFile(file);

                UploadResult result = mediaUploadService.uploadFile(file);
                uploadedPublicIds.add(result.publicId());

                Media media = new Media();
                media.setImageUrl(result.url());
                media.setPublicId(result.publicId());
                media.setTravel(travel);

                Media savedMedia = mediaRepository.save(media);
                uploadedMedia.add(toResponse(savedMedia));
            }

        } catch (ApiException e) {
            cleanupUploadedFiles(uploadedPublicIds);
            throw e;
        } catch (Exception e) {
            cleanupUploadedFiles(uploadedPublicIds);
            throw ApiException.badRequest(
                    "Media upload failed. Post creation cancelled.");
        }
        return uploadedMedia;
    }

    public MediaResponse getImage(UUID id) {
        if (id == null) {
            throw ApiException.badRequest("Media ID is required");
        }

        Media media = mediaRepository
                .findById(id)
                .orElseThrow(() -> ApiException.notFound("Media not found"));

        return toResponse(media);
    }

    @Transactional
    public MediaResponse deleteImageByPublicId(String publicId) {
        if (publicId == null || publicId.isBlank()) {
            throw ApiException.badRequest("Public ID is required");
        }

        Media media = mediaRepository
                .findByPublicId(publicId)
                .orElseThrow(() -> ApiException.notFound("Media not found"));
        TravelOwnerAuthorization.assertCanManage(media.getTravel());

        mediaUploadService.deleteFile(media.getPublicId());
        mediaRepository.delete(media);
        return toResponse(media);
    }

    private MediaResponse toResponse(Media media) {
        return new MediaResponse(media.getId(), media.getImageUrl(), media.getPublicId());
    }

    private void validateFile(MultipartFile file) {
        if (file == null || file.isEmpty()) {
            throw ApiException.badRequest("Uploaded file cannot be empty");
        }
    }


    private void cleanupUploadedFiles(List<String> uploadedPublicIds) {
        if (uploadedPublicIds.isEmpty()) {
            return;
        }

        try {
            mediaUploadService.deleteOrphanedFiles(uploadedPublicIds);
        } catch (Exception e) {
            log.error(
                    "Failed to cleanup orphaned Cloudinary files. publicIds={}",
                    uploadedPublicIds,
                    e);
        }
    }

    public List<MediaResponse> getImages(UUID travelId) {
        if (travelId == null) {
            throw ApiException.badRequest("Travel ID is required");
        }

        return mediaRepository.findByTravelId(travelId).stream()
                .map(this::toResponse)
                .toList();
    }
}
