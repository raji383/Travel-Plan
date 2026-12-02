package travel_plan.travel.service;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import lombok.AllArgsConstructor;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import travel_plan.travel.exceptions.ApiException;
import travel_plan.travel.model.Media;
import travel_plan.travel.model.Travel;
import travel_plan.travel.repository.MediaRepository;
import travel_plan.travel.repository.TravelRepository;
import travel_plan.travel.service.MediaUploadService.UploadResult;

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
    public List<String> create(
            List<MultipartFile> files,
            UUID travelId,
            UUID userId) {
        // Validation

        if (userId == null) {
            throw ApiException.notFound("User not found");
        }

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

        long existingImages = mediaRepository.countByTravelIdAndType(travelId);

        if (existingImages + files.size() > MAX_PRODUCT_IMAGES) {
            long remaining = MAX_PRODUCT_IMAGES - existingImages;

            throw ApiException.badRequest(
                    "Maximum 5 media files allowed. " +
                            "You can upload only " +
                            Math.max(remaining, 0) +
                            " more image(s)");
        }
        Optional<Media> oldAvatar = mediaRepository.findByTravelId(travelId)
                .stream()
                .findFirst();
        // Upload Loop

        List<String> uploadedPublicIds = new ArrayList<>();
        List<String> uploadedUrls = new ArrayList<>();

        try {
            for (MultipartFile file : files) {
                validateFile(file);

                // Upload to Cloudinary
                UploadResult result = mediaUploadService.uploadFile(file);
                uploadedPublicIds.add(result.publicId());

                uploadedUrls.add(result.url());
                // Create Media entity
                Media media = new Media();
                media.setImageUrl(result.url());
                media.setPublicId(result.publicId());
                media.setTravel(travel);

                // Save new media
                Media savedMedia = mediaRepository.save(media);

            }

            Media oldAvatarMedia = oldAvatar.get();
            mediaRepository.delete(oldAvatarMedia);
            deleteCloudinaryFileSafely(oldAvatarMedia);

        } catch (ApiException e) {
            cleanupUploadedFiles(uploadedPublicIds);
            throw e;
        } catch (Exception e) {
            cleanupUploadedFiles(uploadedPublicIds);
            throw ApiException.badRequest(
                    "Media upload failed. Post creation cancelled.");
        }
        return uploadedUrls;
    }

    // Get image

    public Map<String, String> getImage(String id) {
        if (id == null || id.isBlank()) {
            throw ApiException.badRequest("Media ID is required");
        }

        Media media = mediaRepository
                .findById(id)
                .orElseThrow(() -> ApiException.notFound("Media not found"));

        return Map.of("image", media.getImageUrl());
    }


    @Transactional
    public Map<String, String> deleteImageByUrl(String imageUrl, String ownerId) {
        if (imageUrl == null || imageUrl.isBlank()) {
            throw ApiException.badRequest("Image URL is required");
        }

        if (ownerId == null || ownerId.isBlank()) {
            throw ApiException.notFound("User not found");
        }

        // 1. Find by URL instead of ID
        Media media = mediaRepository
                .findByImageUrl(imageUrl)
                .orElseThrow(() -> ApiException.notFound("Media not found"));

        Travel productId = media.getTravel(); // Assuming your Media entity stores this

        // 2. Delete Mongo record
        mediaRepository.delete(media);

        // 3. Delete Cloudinary file
        deleteCloudinaryFileSafely(media);

        // 4. Send event to Product Service via Kafka
       

        return Map.of("image", imageUrl);
    }

    // File validation

    private void validateFile(MultipartFile file) {
        if (file == null || file.isEmpty()) {
            throw ApiException.badRequest("Uploaded file cannot be empty");
        }
    }

    // Cloudinary cleanup

    public void deleteCloudinaryFileSafely(Media media) {
        if (media.getPublicId() == null || media.getPublicId().isBlank()) {
            log.warn(
                    "Cannot delete Cloudinary file because publicId is missing. mediaId={}",
                    media.getId());
            return;
        }

        try {
            mediaUploadService.deleteFile(media.getPublicId());
        } catch (Exception e) {
            log.error(
                    "Failed to delete Cloudinary file. publicId={}, mediaId={}",
                    media.getPublicId(),
                    media.getId(),
                    e);
        }
    }

    // Cleanup newly uploaded files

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
}
