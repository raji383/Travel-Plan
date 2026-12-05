package travel_plan.travel.service;

import java.io.IOException;
import java.util.List;
import java.util.Map;

import org.apache.tika.Tika;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import com.cloudinary.Cloudinary;
import com.cloudinary.utils.ObjectUtils;

import lombok.RequiredArgsConstructor;
import travel_plan.travel.exceptions.ApiException;

@Service
@RequiredArgsConstructor
public class MediaUploadService {
    private final Cloudinary cloudinary;
    private final Tika tika = new Tika();

    private static final List<String> ALLOWED_MIME_TYPES = List.of(
            "image/jpeg",
            "image/png",
            "image/webp");

    public record UploadResult(String url, String publicId) {
    }

    public UploadResult uploadFile(MultipartFile file) throws IOException {

        String realMimeType = tika.detect(file.getBytes(), file.getOriginalFilename());

        // Check mime type
        if (!ALLOWED_MIME_TYPES.contains(realMimeType)) {
            throw ApiException.badRequest("Invalid media uploaded: " + realMimeType);
        }

        try {
            @SuppressWarnings("unchecked")
            Map<String, Object> uploadResult = cloudinary.uploader().upload(
                    file.getBytes(), // Upload directly from bytes in memory
                    ObjectUtils.asMap("resource_type", "auto"));

            return new UploadResult(
                    uploadResult.get("secure_url").toString(),
                    uploadResult.get("public_id").toString());

        } catch (Exception e) {
            throw ApiException.badRequest("Failed to upload file to cloud storage");
        }
    }

    public void deleteOrphanedFiles(List<String> publicIds) {
        for (String publicId : publicIds) {
            try {
                cloudinary.uploader().destroy(publicId, ObjectUtils.emptyMap());
            } catch (Exception e) {
                throw new RuntimeException("Failed to delete orphaned file", e);
            }
        }
    }

    public void deleteFile(String publicId) {
        try {
            cloudinary.uploader().destroy(
                    publicId,
                    ObjectUtils.emptyMap());

        } catch (Exception e) {

            throw new RuntimeException(
                    "Failed to delete Cloudinary file",
                    e);
        }
    }
}