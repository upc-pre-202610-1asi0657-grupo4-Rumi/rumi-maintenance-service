package com.rumi.maintenance.infrastructure.web;

import com.rumi.maintenance.MaintenanceFixtures;
import com.rumi.maintenance.application.PhotoUploadApplicationService;
import com.rumi.maintenance.application.PhotoUploadPolicy;
import com.rumi.maintenance.infrastructure.storage.FakePhotoStorage;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;

import java.time.Clock;
import java.time.Duration;
import java.time.ZoneOffset;

/**
 * The photo use cases of the web tests, over the fake storage and a fixed clock (F2).
 */
@TestConfiguration(proxyBeanMethods = false)
public class FakePhotoStorageOfTheTests {

    static final long MAX_PHOTO_BYTES = 5L * 1024 * 1024;

    @Bean
    PhotoUploadApplicationService photoUploadApplicationService() {
        return new PhotoUploadApplicationService(new FakePhotoStorage(),
                new PhotoUploadPolicy(MAX_PHOTO_BYTES, Duration.ofMinutes(5), Duration.ofMinutes(15)),
                Clock.fixed(MaintenanceFixtures.NOW, ZoneOffset.UTC));
    }
}
