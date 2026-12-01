package com.rumi.maintenance.infrastructure.web.dto;

import io.swagger.v3.oas.annotations.media.Schema;

import java.time.Instant;
import java.util.Map;

@Schema(name = "PhotoUploadResponse", description = "Where to upload the photo and how to refer to it afterwards")
public record PhotoUploadResponseDto(
        @Schema(description = "Key of the object in the private bucket",
                example = "buildings/7a9b3c1d-2e4f-4b6a-8c0d-1e2f3a4b5c6d/damage-reports/"
                        + "0f8e2c4a-6b1d-4e3f-9a7c-5d2b8e6f1a34.jpg")
        String objectKey,
        @Schema(description = "Presigned URL: send the file with a single HTTP PUT before expiresAt")
        String uploadUrl,
        @Schema(description = "Stable address of the photo. Send it as photoUrl when reporting the damage or recording "
                + "the finding; the responses return it as a read URL signed for a short time")
        String photoUrl,
        @Schema(description = "Presigned URL to show the photo right after uploading it")
        String readUrl,
        @Schema(description = "When the upload URL stops working (5 minutes)", example = "2026-11-30T15:05:00Z")
        Instant expiresAt,
        @Schema(description = "Headers the PUT must carry exactly as given", example = "{\"Content-Type\": \"image/jpeg\"}")
        Map<String, String> headers
) {
}
