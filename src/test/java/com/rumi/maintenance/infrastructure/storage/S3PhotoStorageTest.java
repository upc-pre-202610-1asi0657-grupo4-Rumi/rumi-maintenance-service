package com.rumi.maintenance.infrastructure.storage;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import software.amazon.awssdk.auth.credentials.AwsBasicCredentials;
import software.amazon.awssdk.auth.credentials.StaticCredentialsProvider;
import software.amazon.awssdk.regions.Region;
import software.amazon.awssdk.services.s3.S3Configuration;
import software.amazon.awssdk.services.s3.presigner.S3Presigner;

import java.net.URI;
import java.time.Duration;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Signing happens locally, so these tests need neither MinIO nor AWS: they check the shape of the signed URLs.
 */
class S3PhotoStorageTest {

    private static final String KEY = "buildings/7a9b3c1d-2e4f-4b6a-8c0d-1e2f3a4b5c6d/damage-reports/"
            + "0f8e2c4a-6b1d-4e3f-9a7c-5d2b8e6f1a34.jpg";
    private static final String MINIO = "http://localhost:9000";

    private final S3Presigner minioPresigner = S3Presigner.builder()
            .region(Region.US_EAST_1)
            .credentialsProvider(StaticCredentialsProvider.create(
                    AwsBasicCredentials.create("test-access-key", "test-secret-key")))
            .endpointOverride(URI.create(MINIO))
            .serviceConfiguration(S3Configuration.builder().pathStyleAccessEnabled(true).build())
            .build();

    private final S3PhotoStorage minio = new S3PhotoStorage(minioPresigner,
            new StorageProperties.S3("rumi-maintenance-photos", "us-east-1", MINIO + "/"));

    @AfterEach
    void closePresigner() {
        minioPresigner.close();
    }

    @Test
    void signsAPutForTheBrowserHostWithTheTypeAndTheSize() {
        var put = minio.presignUpload(KEY, "image/jpeg", 245_760, Duration.ofMinutes(5));

        assertThat(put.url()).startsWith(MINIO + "/rumi-maintenance-photos/" + KEY + "?");
        assertThat(put.url()).contains("X-Amz-Algorithm=AWS4-HMAC-SHA256", "X-Amz-Expires=300",
                "X-Amz-Signature=");
        assertThat(signedHeaders(put.url())).contains("content-length", "content-type", "host");
        assertThat(put.headers()).containsExactlyEntriesOf(java.util.Map.of("Content-Type", "image/jpeg"));
    }

    @Test
    void signsAReadForTheGivenTime() {
        String read = minio.presignRead(KEY, Duration.ofMinutes(15));

        assertThat(read).startsWith(MINIO + "/rumi-maintenance-photos/" + KEY + "?").contains("X-Amz-Expires=900");
    }

    @Test
    void theStableAddressIsPathStyleWithMinioAndLeadsBackToTheKey() {
        String address = minio.objectUrl(KEY);

        assertThat(address).isEqualTo(MINIO + "/rumi-maintenance-photos/" + KEY);
        assertThat(minio.objectKeyOf(address)).contains(KEY);
        assertThat(minio.objectKeyOf(address + "?X-Amz-Signature=abc")).isEmpty();
        assertThat(minio.objectKeyOf("https://storage.example.com/rumi/damage/floor2-wall.jpg")).isEmpty();
    }

    @Test
    void theStableAddressIsVirtualHostedOnAmazonS3() {
        S3PhotoStorage s3 = new S3PhotoStorage(minioPresigner,
                new StorageProperties.S3("rumi-photos-prod", "us-east-1", null));

        assertThat(s3.objectUrl(KEY)).isEqualTo("https://rumi-photos-prod.s3.us-east-1.amazonaws.com/" + KEY);
        assertThat(s3.objectKeyOf(s3.objectUrl(KEY))).contains(KEY);
    }

    private static String signedHeaders(String url) {
        for (String parameter : URI.create(url).getRawQuery().split("&")) {
            if (parameter.startsWith("X-Amz-SignedHeaders=")) {
                return java.net.URLDecoder.decode(parameter.substring("X-Amz-SignedHeaders=".length()),
                        java.nio.charset.StandardCharsets.UTF_8);
            }
        }
        return "";
    }
}
