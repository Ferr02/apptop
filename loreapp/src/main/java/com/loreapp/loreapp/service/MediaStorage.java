package com.loreapp.loreapp.service;

import com.cloudinary.Cloudinary;
import com.cloudinary.Transformation;
import com.cloudinary.utils.ObjectUtils;
import com.loreapp.loreapp.entity.EventMedia;
import com.loreapp.loreapp.entity.User;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.util.Map;

/**
 * The only class that talks to Cloudinary. Photos are stored as "authenticated" assets: they have no
 * public address, only signed ones that this class generates. To switch to addresses that expire (or to
 * another storage service) only {@link #thumbUrl}, {@link #fullUrl}, {@link #upload} and {@link #delete}
 * have to change.
 */
@Service
public class MediaStorage {

    public record StoredImage(String publicId, long version, String format, int width, int height) {}

    private final Cloudinary cloudinary;
    private final boolean configured;

    public MediaStorage(@Value("${cloudinary.cloud-name:}") String cloudName,
                        @Value("${cloudinary.api-key:}") String apiKey,
                        @Value("${cloudinary.api-secret:}") String apiSecret) {
        this.configured = !cloudName.isBlank() && !apiKey.isBlank() && !apiSecret.isBlank();
        this.cloudinary = new Cloudinary(ObjectUtils.asMap(
            "cloud_name", cloudName, "api_key", apiKey, "api_secret", apiSecret, "secure", true));
    }

    public StoredImage upload(byte[] jpeg, String folder) {
        requireConfigured();
        try {
            Map<?, ?> result = cloudinary.uploader().upload(jpeg, ObjectUtils.asMap(
                "resource_type", "image",
                "type", "authenticated",
                "folder", folder,
                "use_filename", false,
                "unique_filename", true,
                "overwrite", false));
            return new StoredImage(
                (String) result.get("public_id"),
                ((Number) result.get("version")).longValue(),
                (String) result.get("format"),
                ((Number) result.get("width")).intValue(),
                ((Number) result.get("height")).intValue());
        } catch (IOException e) {
            throw new RuntimeException("No s'ha pogut pujar la foto", e);
        }
    }

    public void delete(String publicId) {
        requireConfigured();
        try {
            cloudinary.uploader().destroy(publicId, ObjectUtils.asMap(
                "resource_type", "image", "type", "authenticated", "invalidate", true));
        } catch (IOException e) {
            throw new RuntimeException("No s'ha pogut esborrar la foto", e);
        }
    }

    /** Small square picture for the timeline card and the grid. */
    public String thumbUrl(EventMedia media) {
        return signedUrl(media, new Transformation().width(400).height(400).crop("fill").gravity("auto").quality("auto"));
    }

    /** Picture for the full-screen viewer. */
    public String fullUrl(EventMedia media) {
        return signedUrl(media, new Transformation().width(1600).crop("limit").quality("auto"));
    }

    /** Square picture for the group page and the search results. Null when the group has no photo. */
    public String groupPhotoUrl(String publicId, Long version, String format) {
        if (publicId == null) return null;
        return signedUrl(publicId, version == null ? 0 : version, format,
            new Transformation().width(600).height(600).crop("fill").gravity("auto").quality("auto"));
    }

    /** Small square picture of a person, for lists and conversations. Null when they have no photo. */
    public String avatarUrl(User user) {
        if (user.getPhotoPublicId() == null) return null;
        return signedUrl(user.getPhotoPublicId(), user.getPhotoVersion() == null ? 0 : user.getPhotoVersion(),
            user.getPhotoFormat(),
            new Transformation().width(200).height(200).crop("fill").gravity("auto").quality("auto"));
    }

    /** The whole picture of a person, for the full-screen view. */
    public String avatarFullUrl(User user) {
        if (user.getPhotoPublicId() == null) return null;
        return signedUrl(user.getPhotoPublicId(), user.getPhotoVersion() == null ? 0 : user.getPhotoVersion(),
            user.getPhotoFormat(), new Transformation().width(1600).crop("limit").quality("auto"));
    }

    /** The whole picture (not cropped) for the full-screen view of the group photo. */
    public String groupPhotoFullUrl(String publicId, Long version, String format) {
        if (publicId == null) return null;
        return signedUrl(publicId, version == null ? 0 : version, format,
            new Transformation().width(1600).crop("limit").quality("auto"));
    }

    /** Small square picture of an adoptee, for the ranking. Null when it has no photo. */
    public String adopteePhotoUrl(String publicId, Long version, String format) {
        return groupPhotoUrl(publicId, version, format);
    }

    /** The whole picture of an adoptee, for the full-screen view. */
    public String adopteePhotoFullUrl(String publicId, Long version, String format) {
        return groupPhotoFullUrl(publicId, version, format);
    }

    private String signedUrl(EventMedia media, Transformation transformation) {
        return signedUrl(media.getPublicId(), media.getVersion(), media.getFormat(), transformation);
    }

    private String signedUrl(String publicId, long version, String format, Transformation transformation) {
        return cloudinary.url()
            .secure(true)
            .resourceType("image")
            .type("authenticated")
            .signed(true)
            .version(version)
            .format(format)
            .transformation(transformation)
            .generate(publicId);
    }

    private void requireConfigured() {
        if (!configured) {
            throw new RuntimeException("El servei de fotos no està configurat (falten les claus de Cloudinary)");
        }
    }
}
