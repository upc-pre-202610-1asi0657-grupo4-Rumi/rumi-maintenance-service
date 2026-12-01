package com.rumi.maintenance.application;

import java.time.Duration;
import java.util.Map;
import java.util.Optional;

/**
 * Port of the file storage where the photos of damage reports and inspection findings are kept. The adapters live in
 * infrastructure: a fake by default and S3 (Amazon S3 in the cloud, MinIO in the local stack). The service never
 * moves the bytes of a photo; it only signs URLs.
 */
public interface PhotoStorage {

    /**
     * Signs a URL for a single PUT of an object.
     *
     * @param objectKey   key of the object to create
     * @param contentType MIME type the client must send
     * @param sizeBytes   exact size the client must send
     * @param ttl         how long the URL stays valid
     */
    PresignedPut presignUpload(String objectKey, String contentType, long sizeBytes, Duration ttl);

    /** Signs a URL to read an object for {@code ttl}. */
    String presignRead(String objectKey, Duration ttl);

    /** Stable (unsigned) address of an object, the one stored with the damage report or the finding. */
    String objectUrl(String objectKey);

    /** The key of the object if {@code url} is the stable address of an object of this storage. */
    Optional<String> objectKeyOf(String url);

    /**
     * A presigned PUT.
     *
     * @param url     the signed URL
     * @param headers headers the request must carry, as signed
     */
    record PresignedPut(String url, Map<String, String> headers) {

        public PresignedPut {
            headers = Map.copyOf(headers);
        }
    }
}
