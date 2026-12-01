package com.rumi.maintenance.application;

import java.time.Instant;
import java.util.Map;

/**
 * Where and how to upload a photo, and how to refer to it afterwards.
 *
 * @param objectKey       key of the object in the file storage (buildings/{buildingId}/{folder}/{uuid}.{ext})
 * @param uploadUrl       presigned URL for a single HTTP PUT of the file; it expires at {@code expiresAt}
 * @param photoUrl        stable address of the photo, the one to send as photoUrl when reporting the damage or
 *                        recording the finding; the bucket is private, so it cannot be opened directly
 * @param readUrl         presigned URL to show the photo right after uploading it
 * @param expiresAt       when the upload URL stops working
 * @param requiredHeaders headers the PUT must carry exactly as given (the Content-Type is part of the signature)
 */
public record PhotoUpload(
        String objectKey,
        String uploadUrl,
        String photoUrl,
        String readUrl,
        Instant expiresAt,
        Map<String, String> requiredHeaders
) {

    public PhotoUpload {
        requiredHeaders = Map.copyOf(requiredHeaders);
    }
}
