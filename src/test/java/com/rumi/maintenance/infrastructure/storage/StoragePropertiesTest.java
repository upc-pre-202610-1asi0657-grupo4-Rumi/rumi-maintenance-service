package com.rumi.maintenance.infrastructure.storage;

import org.junit.jupiter.api.Test;
import org.springframework.util.unit.DataSize;

import java.time.Duration;

import static org.assertj.core.api.Assertions.assertThat;

class StoragePropertiesTest {

    @Test
    void defaultsToTheFakeWithFiveMegabytesAndFiveMinutes() {
        StorageProperties properties = new StorageProperties(" ", null, null, null, null);

        assertThat(properties.provider()).isEqualTo("fake");
        assertThat(properties.maxPhotoSize()).isEqualTo(DataSize.ofMegabytes(5));
        assertThat(properties.uploadTtl()).isEqualTo(Duration.ofMinutes(5));
        assertThat(properties.readTtl()).isEqualTo(Duration.ofMinutes(15));
        assertThat(properties.s3().bucket()).isEqualTo("rumi-maintenance-photos");
        assertThat(properties.s3().region()).isEqualTo("us-east-1");
        assertThat(properties.s3().publicEndpoint()).isNull();
    }
}
