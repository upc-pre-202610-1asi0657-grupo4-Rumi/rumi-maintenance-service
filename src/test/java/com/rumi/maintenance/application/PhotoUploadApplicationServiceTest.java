package com.rumi.maintenance.application;

import com.rumi.maintenance.MaintenanceFixtures;
import com.rumi.maintenance.infrastructure.storage.FakePhotoStorage;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Duration;
import java.time.ZoneOffset;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class PhotoUploadApplicationServiceTest {

    private static final UUID BUILDING_ID = MaintenanceFixtures.BUILDING_ID;
    private static final UUID OTHER_BUILDING_ID = MaintenanceFixtures.OTHER_BUILDING_ID;
    private static final long MAX_BYTES = 5L * 1024 * 1024;
    private static final String FAKE_BASE = "https://photos.rumi.invalid/";

    private final PhotoUploadApplicationService service = new PhotoUploadApplicationService(new FakePhotoStorage(),
            new PhotoUploadPolicy(MAX_BYTES, Duration.ofMinutes(5), Duration.ofMinutes(15)),
            Clock.fixed(MaintenanceFixtures.NOW, ZoneOffset.UTC));

    private static RequestPhotoUploadCommand command(String contentType, long sizeBytes) {
        return new RequestPhotoUploadCommand(BUILDING_ID, PhotoPurpose.DAMAGE_REPORT, contentType, sizeBytes);
    }

    @Test
    void signsTheUploadUnderTheFolderOfTheBuildingForFiveMinutes() {
        PhotoUpload upload = service.requestUpload(command("image/jpeg", 245_760));

        assertThat(upload.objectKey())
                .matches("buildings/" + BUILDING_ID + "/damage-reports/[0-9a-f-]{36}\\.jpg");
        assertThat(upload.photoUrl()).isEqualTo(FAKE_BASE + upload.objectKey());
        assertThat(upload.uploadUrl()).startsWith(upload.photoUrl() + "?").contains("expires-in=300");
        assertThat(upload.readUrl()).startsWith(upload.photoUrl() + "?").contains("expires-in=900");
        assertThat(upload.expiresAt()).isEqualTo(MaintenanceFixtures.NOW.plus(Duration.ofMinutes(5)));
        assertThat(upload.requiredHeaders()).containsEntry("Content-Type", "image/jpeg");
    }

    @Test
    void usesTheFolderAndTheExtensionOfThePhoto() {
        PhotoUpload upload = service.requestUpload(new RequestPhotoUploadCommand(BUILDING_ID,
                PhotoPurpose.INSPECTION_FINDING, " IMAGE/PNG ", 1_000));

        assertThat(upload.objectKey()).startsWith("buildings/" + BUILDING_ID + "/inspection-findings/").endsWith(".png");
        assertThat(upload.requiredHeaders()).containsEntry("Content-Type", "image/png");
        assertThat(service.requestUpload(command("image/webp", 1_000)).objectKey()).endsWith(".webp");
    }

    @Test
    void everyUploadGetsItsOwnKey() {
        assertThat(service.requestUpload(command("image/jpeg", 1_000)).objectKey())
                .isNotEqualTo(service.requestUpload(command("image/jpeg", 1_000)).objectKey());
    }

    @Test
    void acceptsOnlyJpegPngAndWebp() {
        assertThatThrownBy(() -> service.requestUpload(command("image/gif", 1_000)))
                .isInstanceOf(InvalidPhotoException.class)
                .hasMessage("The photo must be image/jpeg, image/png or image/webp");
        assertThatThrownBy(() -> service.requestUpload(command("application/pdf", 1_000)))
                .isInstanceOf(InvalidPhotoException.class);
        assertThatThrownBy(() -> service.requestUpload(command("image/jpeg; charset=utf-8", 1_000)))
                .isInstanceOf(InvalidPhotoException.class);
        assertThatThrownBy(() -> service.requestUpload(command(" ", 1_000)))
                .isInstanceOf(InvalidPhotoException.class)
                .hasMessage("contentType is required");
    }

    @Test
    void acceptsUpToFiveMegabytes() {
        assertThat(service.requestUpload(command("image/jpeg", MAX_BYTES)).objectKey()).isNotBlank();
        assertThatThrownBy(() -> service.requestUpload(command("image/jpeg", MAX_BYTES + 1)))
                .isInstanceOf(InvalidPhotoException.class)
                .hasMessage("The photo must have at most " + MAX_BYTES + " bytes");
        assertThatThrownBy(() -> service.requestUpload(command("image/jpeg", 0)))
                .isInstanceOf(InvalidPhotoException.class)
                .hasMessage("sizeBytes must be greater than zero");
    }

    @Test
    void signsTheReadUrlOfAPhotoOfTheSameBuildingOnly() {
        PhotoUpload upload = service.requestUpload(command("image/jpeg", 1_000));

        assertThat(service.readableUrl(BUILDING_ID, upload.photoUrl()))
                .startsWith(upload.photoUrl() + "?fake-read=true");
        assertThat(service.readableUrl(OTHER_BUILDING_ID, upload.photoUrl())).isEqualTo(upload.photoUrl());
    }

    @Test
    void leavesExternalPhotosAsTheyAre() {
        assertThat(service.readableUrl(BUILDING_ID, MaintenanceFixtures.PHOTO_URL))
                .isEqualTo(MaintenanceFixtures.PHOTO_URL);
    }

    @Test
    void neverSignsAKeyItDidNotCreate() {
        String traversal = FAKE_BASE + "buildings/" + BUILDING_ID + "/../" + OTHER_BUILDING_ID
                + "/damage-reports/" + UUID.randomUUID() + ".jpg";
        String otherFolder = FAKE_BASE + "buildings/" + BUILDING_ID + "/private/" + UUID.randomUUID() + ".jpg";

        assertThat(service.readableUrl(BUILDING_ID, traversal)).isEqualTo(traversal);
        assertThat(service.readableUrl(BUILDING_ID, otherFolder)).isEqualTo(otherFolder);
    }

    @Test
    void aReportCanOnlyUseAPhotoUploadedForItsBuilding() {
        PhotoUpload upload = service.requestUpload(command("image/jpeg", 1_000));

        service.requirePhotoOfBuilding(BUILDING_ID, upload.photoUrl());
        service.requirePhotoOfBuilding(BUILDING_ID, MaintenanceFixtures.PHOTO_URL);
        assertThatThrownBy(() -> service.requirePhotoOfBuilding(OTHER_BUILDING_ID, upload.photoUrl()))
                .isInstanceOf(InvalidPhotoException.class)
                .hasMessage("The photo was not uploaded for this building");
    }
}
