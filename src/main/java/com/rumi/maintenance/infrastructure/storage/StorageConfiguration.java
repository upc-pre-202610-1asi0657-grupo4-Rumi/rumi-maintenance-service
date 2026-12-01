package com.rumi.maintenance.infrastructure.storage;

import com.rumi.maintenance.application.PhotoUploadPolicy;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import software.amazon.awssdk.auth.credentials.DefaultCredentialsProvider;
import software.amazon.awssdk.regions.Region;
import software.amazon.awssdk.services.s3.S3Configuration;
import software.amazon.awssdk.services.s3.presigner.S3Presigner;

import java.net.URI;

/**
 * Wires the PhotoStorage chosen by rumi.storage.provider (fake by default, or s3) and the limits of the uploads.
 */
@Configuration
@EnableConfigurationProperties(StorageProperties.class)
public class StorageConfiguration {

    @Bean
    public PhotoUploadPolicy photoUploadPolicy(StorageProperties properties) {
        return new PhotoUploadPolicy(properties.maxPhotoSize().toBytes(), properties.uploadTtl(),
                properties.readTtl());
    }

    @Bean
    @ConditionalOnProperty(name = "rumi.storage.provider", havingValue = "fake", matchIfMissing = true)
    public FakePhotoStorage fakePhotoStorage() {
        return new FakePhotoStorage();
    }

    /**
     * Credentials come from the default AWS chain (AWS_ACCESS_KEY_ID/AWS_SECRET_ACCESS_KEY, a profile, or the role
     * of the EC2 instance). With MinIO, the public endpoint is the one the browser reaches and path-style addresses
     * are used, because MinIO does not serve buckets as subdomains.
     */
    @Bean(destroyMethod = "close")
    @ConditionalOnProperty(name = "rumi.storage.provider", havingValue = "s3")
    public S3Presigner s3Presigner(StorageProperties properties) {
        StorageProperties.S3 s3 = properties.s3();
        S3Presigner.Builder builder = S3Presigner.builder()
                .region(Region.of(s3.region()))
                .credentialsProvider(DefaultCredentialsProvider.builder().build());
        if (s3.publicEndpoint() != null) {
            builder.endpointOverride(URI.create(s3.publicEndpoint()))
                    .serviceConfiguration(S3Configuration.builder().pathStyleAccessEnabled(true).build());
        }
        return builder.build();
    }

    @Bean
    @ConditionalOnProperty(name = "rumi.storage.provider", havingValue = "s3")
    public S3PhotoStorage s3PhotoStorage(S3Presigner presigner, StorageProperties properties) {
        return new S3PhotoStorage(presigner, properties.s3());
    }
}
