package com.rumi.maintenance.application;

import org.springframework.stereotype.Service;

import java.time.Clock;
import java.time.Instant;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.regex.Pattern;

/**
 * Use cases of the photos (F2): sign the upload of a photo of a building, turn the stored address of a photo into a
 * URL the browser can open, and check that a photo sent with a report belongs to its building.
 * <p>
 * Every object lives under {@code buildings/{buildingId}/}, so a photo can only be shown with the data of its own
 * building: the read URL is signed only when the prefix matches the building of the report or the inspection.
 */
@Service
public class PhotoUploadApplicationService {

    static final Map<String, String> EXTENSIONS = Map.of(
            "image/jpeg", "jpg",
            "image/png", "png",
            "image/webp", "webp"
    );

    /** The only keys this service creates; anything else under the bucket is never signed nor accepted. */
    private static final Pattern OBJECT_KEY = Pattern.compile(
            "buildings/[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}/"
                    + "(damage-reports|inspection-findings)/"
                    + "[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}\\.(jpg|png|webp)");

    private final PhotoStorage storage;
    private final PhotoUploadPolicy policy;
    private final Clock clock;

    public PhotoUploadApplicationService(PhotoStorage storage, PhotoUploadPolicy policy, Clock clock) {
        this.storage = storage;
        this.policy = policy;
        this.clock = clock;
    }

    public PhotoUpload requestUpload(RequestPhotoUploadCommand command) {
        if (command.buildingId() == null) {
            throw new InvalidPhotoException("buildingId is required");
        }
        if (command.purpose() == null) {
            throw new InvalidPhotoException("purpose is required");
        }
        String contentType = normalizedContentType(command.contentType());
        if (command.sizeBytes() <= 0) {
            throw new InvalidPhotoException("sizeBytes must be greater than zero");
        }
        if (command.sizeBytes() > policy.maxSizeBytes()) {
            throw new InvalidPhotoException("The photo must have at most " + policy.maxSizeBytes() + " bytes");
        }
        String objectKey = prefixOf(command.buildingId()) + command.purpose().folder() + "/" + UUID.randomUUID()
                + "." + EXTENSIONS.get(contentType);
        Instant expiresAt = clock.instant().plus(policy.uploadTtl());
        PhotoStorage.PresignedPut put = storage.presignUpload(objectKey, contentType, command.sizeBytes(),
                policy.uploadTtl());
        return new PhotoUpload(objectKey, put.url(), storage.objectUrl(objectKey),
                storage.presignRead(objectKey, policy.readTtl()), expiresAt, put.headers());
    }

    /**
     * The URL to show a photo of the building. A photo of this storage gets a read URL signed for a short time; an
     * external address (photos reported before F2) is returned as it is, and so is a photo of another building, which
     * the private bucket does not serve.
     */
    public String readableUrl(UUID buildingId, String photoUrl) {
        if (photoUrl == null || buildingId == null) {
            return photoUrl;
        }
        return storage.objectKeyOf(photoUrl)
                .filter(key -> isKeyOf(buildingId, key))
                .map(key -> storage.presignRead(key, policy.readTtl()))
                .orElse(photoUrl);
    }

    /** A photo of this storage sent with a report or a finding must have been uploaded for that building. */
    public void requirePhotoOfBuilding(UUID buildingId, String photoUrl) {
        if (photoUrl == null || buildingId == null) {
            return;
        }
        storage.objectKeyOf(photoUrl).ifPresent(key -> {
            if (!isKeyOf(buildingId, key)) {
                throw new InvalidPhotoException("The photo was not uploaded for this building");
            }
        });
    }

    private static String normalizedContentType(String contentType) {
        if (contentType == null || contentType.isBlank()) {
            throw new InvalidPhotoException("contentType is required");
        }
        String normalized = contentType.trim().toLowerCase(Locale.ROOT);
        if (!EXTENSIONS.containsKey(normalized)) {
            throw new InvalidPhotoException("The photo must be image/jpeg, image/png or image/webp");
        }
        return normalized;
    }

    private static boolean isKeyOf(UUID buildingId, String key) {
        return OBJECT_KEY.matcher(key).matches() && key.startsWith(prefixOf(buildingId));
    }

    private static String prefixOf(UUID buildingId) {
        return "buildings/" + buildingId + "/";
    }
}
