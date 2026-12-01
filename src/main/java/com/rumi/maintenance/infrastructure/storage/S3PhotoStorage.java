package com.rumi.maintenance.infrastructure.storage;

import com.rumi.maintenance.application.PhotoStorage;
import software.amazon.awssdk.services.s3.model.GetObjectRequest;
import software.amazon.awssdk.services.s3.model.PutObjectRequest;
import software.amazon.awssdk.services.s3.presigner.S3Presigner;
import software.amazon.awssdk.services.s3.presigner.model.GetObjectPresignRequest;
import software.amazon.awssdk.services.s3.presigner.model.PresignedPutObjectRequest;
import software.amazon.awssdk.services.s3.presigner.model.PutObjectPresignRequest;

import java.net.URI;
import java.net.URISyntaxException;
import java.time.Duration;
import java.util.Map;
import java.util.Optional;

/**
 * PhotoStorage over S3 (rumi.storage.provider=s3): Amazon S3 in the cloud, MinIO in the local stack. It only signs
 * URLs, so it makes no network call. Signing happens locally with the credentials of the default AWS chain.
 * <ul>
 *   <li>The PUT is signed with the Content-Type and the Content-Length the client announced, so the storage refuses a
 *       different type or a different size (the size limit is enforced by the storage, not only by the API).</li>
 *   <li>With a public endpoint (MinIO), addresses are path style: {endpoint}/{bucket}/{key}. Without it (Amazon S3),
 *       they are virtual-hosted: https://{bucket}.s3.{region}.amazonaws.com/{key}.</li>
 * </ul>
 */
public class S3PhotoStorage implements PhotoStorage {

    private final S3Presigner presigner;
    private final String bucket;
    private final String baseUrl;

    public S3PhotoStorage(S3Presigner presigner, StorageProperties.S3 settings) {
        this.presigner = presigner;
        this.bucket = settings.bucket();
        this.baseUrl = settings.publicEndpoint() == null
                ? "https://" + settings.bucket() + ".s3." + settings.region() + ".amazonaws.com/"
                : settings.publicEndpoint() + "/" + settings.bucket() + "/";
    }

    @Override
    public PresignedPut presignUpload(String objectKey, String contentType, long sizeBytes, Duration ttl) {
        PutObjectRequest put = PutObjectRequest.builder()
                .bucket(bucket)
                .key(objectKey)
                .contentType(contentType)
                .contentLength(sizeBytes)
                .build();
        PresignedPutObjectRequest presigned = presigner.presignPutObject(PutObjectPresignRequest.builder()
                .signatureDuration(ttl)
                .putObjectRequest(put)
                .build());
        // The browser sets Host and Content-Length by itself; the client only has to send this one.
        return new PresignedPut(presigned.url().toString(), Map.of("Content-Type", contentType));
    }

    @Override
    public String presignRead(String objectKey, Duration ttl) {
        return presigner.presignGetObject(GetObjectPresignRequest.builder()
                        .signatureDuration(ttl)
                        .getObjectRequest(GetObjectRequest.builder().bucket(bucket).key(objectKey).build())
                        .build())
                .url()
                .toString();
    }

    @Override
    public String objectUrl(String objectKey) {
        return baseUrl + objectKey;
    }

    @Override
    public Optional<String> objectKeyOf(String url) {
        if (url == null || !url.startsWith(baseUrl)) {
            return Optional.empty();
        }
        try {
            URI uri = new URI(url);
            if (uri.getRawQuery() != null || uri.getRawFragment() != null) {
                return Optional.empty();
            }
        } catch (URISyntaxException malformed) {
            return Optional.empty();
        }
        return Optional.of(url.substring(baseUrl.length()));
    }
}
