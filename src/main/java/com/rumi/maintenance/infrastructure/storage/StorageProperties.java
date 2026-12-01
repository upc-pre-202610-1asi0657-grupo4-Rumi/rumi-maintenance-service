package com.rumi.maintenance.infrastructure.storage;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.util.unit.DataSize;

import java.time.Duration;

/**
 * Settings of the photo storage (rumi.storage). No credentials here: the s3 adapter takes them from the default AWS
 * chain (environment, profile or the role of the instance).
 *
 * @param provider     fake (default: URLs that point nowhere) or s3 (Amazon S3, or MinIO in the local stack)
 * @param maxPhotoSize largest photo accepted
 * @param uploadTtl    validity of an upload URL
 * @param readTtl      validity of a read URL
 * @param s3           settings of the s3 adapter
 */
@ConfigurationProperties(prefix = "rumi.storage")
public record StorageProperties(
        String provider,
        DataSize maxPhotoSize,
        Duration uploadTtl,
        Duration readTtl,
        S3 s3
) {

    public StorageProperties {
        provider = provider == null || provider.isBlank() ? "fake" : provider.trim();
        maxPhotoSize = maxPhotoSize == null ? DataSize.ofMegabytes(5) : maxPhotoSize;
        uploadTtl = uploadTtl == null ? Duration.ofMinutes(5) : uploadTtl;
        readTtl = readTtl == null ? Duration.ofMinutes(15) : readTtl;
        s3 = s3 == null ? new S3(null, null, null) : s3;
    }

    /**
     * @param bucket         private bucket of the photos
     * @param region         AWS region (us-east-1)
     * @param publicEndpoint endpoint the browser reaches, for MinIO (http://localhost:9000); empty for Amazon S3. URLs
     *                       are signed for this host, so it must be the one the browser uses
     */
    public record S3(String bucket, String region, String publicEndpoint) {

        public S3 {
            bucket = bucket == null || bucket.isBlank() ? "rumi-maintenance-photos" : bucket.trim();
            region = region == null || region.isBlank() ? "us-east-1" : region.trim();
            publicEndpoint = publicEndpoint == null || publicEndpoint.isBlank() ? null
                    : stripTrailingSlash(publicEndpoint.trim());
        }

        private static String stripTrailingSlash(String value) {
            return value.endsWith("/") ? value.substring(0, value.length() - 1) : value;
        }
    }
}
