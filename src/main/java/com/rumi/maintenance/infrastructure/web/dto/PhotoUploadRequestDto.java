package com.rumi.maintenance.infrastructure.web.dto;

import com.rumi.maintenance.application.PhotoPurpose;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

import java.util.UUID;

@Schema(name = "PhotoUploadRequest", description = "Photo the client is about to upload")
public record PhotoUploadRequestDto(
        @Schema(description = "Building the photo belongs to", example = "7a9b3c1d-2e4f-4b6a-8c0d-1e2f3a4b5c6d",
                requiredMode = Schema.RequiredMode.REQUIRED)
        @NotNull
        UUID buildingId,
        @Schema(description = "What the photo documents: DAMAGE_REPORT (any member of the building) or "
                + "INSPECTION_FINDING (the administrator)", example = "DAMAGE_REPORT",
                requiredMode = Schema.RequiredMode.REQUIRED)
        @NotNull
        PhotoPurpose purpose,
        @Schema(description = "MIME type of the file: image/jpeg, image/png or image/webp", example = "image/jpeg",
                requiredMode = Schema.RequiredMode.REQUIRED)
        @NotBlank
        @Size(max = 100)
        String contentType,
        @Schema(description = "Exact size of the file in bytes (at most 5 MB). The storage refuses a file of another "
                + "size", example = "245760", requiredMode = Schema.RequiredMode.REQUIRED)
        @NotNull
        @Positive
        Long sizeBytes
) {
}
