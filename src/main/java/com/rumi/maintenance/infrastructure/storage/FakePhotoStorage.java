package com.rumi.maintenance.infrastructure.storage;

import com.rumi.maintenance.application.PhotoStorage;

import java.time.Duration;
import java.util.Map;
import java.util.Optional;

/**
 * PhotoStorage by default (rumi.storage.provider=fake): it signs nothing and nothing leaves the process. The URLs
 * have the same shape as the real ones but point to a host that does not exist, so the API can be tested without
 * credentials or MinIO.
 */
public class FakePhotoStorage implements PhotoStorage {

    static final String BASE_URL = "https://photos.rumi.invalid/";

    @Override
    public PresignedPut presignUpload(String objectKey, String contentType, long sizeBytes, Duration ttl) {
        return new PresignedPut(objectUrl(objectKey) + "?fake-upload=true&expires-in=" + ttl.toSeconds(),
                Map.of("Content-Type", contentType));
    }

    @Override
    public String presignRead(String objectKey, Duration ttl) {
        return objectUrl(objectKey) + "?fake-read=true&expires-in=" + ttl.toSeconds();
    }

    @Override
    public String objectUrl(String objectKey) {
        return BASE_URL + objectKey;
    }

    @Override
    public Optional<String> objectKeyOf(String url) {
        if (url == null || !url.startsWith(BASE_URL) || url.contains("?")) {
            return Optional.empty();
        }
        return Optional.of(url.substring(BASE_URL.length()));
    }
}
