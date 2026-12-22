package travel_plan.travel.controller;

import java.util.List;
import java.util.UUID;

import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import lombok.AllArgsConstructor;
import travel_plan.travel.dto.response.MediaResponse;
import travel_plan.travel.service.MediaService;

@RestController
@RequestMapping("api/travels/media")
@AllArgsConstructor
public class MediaController {
    private final MediaService mediaService;

    @PostMapping("")
    @PreAuthorize("hasAnyRole('ADMIN', 'TRAVEL_MANAGER')")
    public ResponseEntity<List<MediaResponse>> create(
            @RequestPart("media") List<MultipartFile> media,
            @RequestParam UUID travelId) {
        List<MediaResponse> response = mediaService.create(media, travelId);
        return ResponseEntity.ok(response);
    }

    @GetMapping("/{id}")
    public ResponseEntity<MediaResponse> getImage(@PathVariable UUID id) {
        return ResponseEntity.ok(mediaService.getImage(id));
    }

    @GetMapping("/{travelId}/images")
    public ResponseEntity<List<MediaResponse>> getImages(@PathVariable UUID travelId) {
        return ResponseEntity.ok(mediaService.getImages(travelId));
    }

    @DeleteMapping
    @PreAuthorize("hasAnyRole('ADMIN', 'TRAVEL_MANAGER')")
    public ResponseEntity<MediaResponse> deleteMedia(@RequestParam String publicId) {
        return ResponseEntity.ok(mediaService.deleteImageByPublicId(publicId));
    }
}
