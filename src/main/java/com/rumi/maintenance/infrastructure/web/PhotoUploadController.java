package com.rumi.maintenance.infrastructure.web;

import com.rumi.maintenance.application.PhotoPurpose;
import com.rumi.maintenance.application.PhotoUpload;
import com.rumi.maintenance.application.PhotoUploadApplicationService;
import com.rumi.maintenance.application.RequestPhotoUploadCommand;
import com.rumi.maintenance.infrastructure.web.dto.PhotoUploadRequestDto;
import com.rumi.maintenance.infrastructure.web.dto.PhotoUploadResponseDto;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.ExampleObject;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ProblemDetail;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/uploads")
@Tag(name = "Photo uploads", description = "Presigned URLs to upload the photos of damage reports and findings (F2)")
public class PhotoUploadController {

    private static final String UPLOAD_FINDING_PHOTOS = "upload photos of inspection findings";

    private final PhotoUploadApplicationService photoUploadService;

    public PhotoUploadController(PhotoUploadApplicationService photoUploadService) {
        this.photoUploadService = photoUploadService;
    }

    @Operation(
            summary = "Get a presigned URL to upload a photo",
            description = "Returns a URL for a single HTTP PUT of the photo straight to the private file storage "
                    + "(Amazon S3, or MinIO in the local stack); the service never receives the file. The URL "
                    + "expires in 5 minutes and is signed with the Content-Type and the size given, so the storage "
                    + "refuses another type or size. The object key is buildings/{buildingId}/..., and the photoUrl "
                    + "of the answer is the one to send with the damage report or the finding. Any member of the "
                    + "building uploads a DAMAGE_REPORT photo; only its administrator uploads an INSPECTION_FINDING "
                    + "photo."
    )
    @io.swagger.v3.oas.annotations.parameters.RequestBody(
            required = true,
            content = @Content(
                    mediaType = MediaType.APPLICATION_JSON_VALUE,
                    schema = @Schema(implementation = PhotoUploadRequestDto.class),
                    examples = @ExampleObject(name = "Photo of a damage", value = OpenApiExamples.PHOTO_UPLOAD_REQUEST)
            )
    )
    @ApiResponse(
            responseCode = "201",
            description = "Upload URL signed",
            content = @Content(
                    mediaType = MediaType.APPLICATION_JSON_VALUE,
                    schema = @Schema(implementation = PhotoUploadResponseDto.class),
                    examples = @ExampleObject(name = "Signed upload", value = OpenApiExamples.PHOTO_UPLOAD_RESPONSE)
            )
    )
    @ApiResponse(
            responseCode = "400",
            description = "A field is missing, the type is not image/jpeg, image/png or image/webp, or the size is "
                    + "zero or larger than 5 MB",
            content = @Content(
                    mediaType = OpenApiExamples.PROBLEM_JSON,
                    schema = @Schema(implementation = ProblemDetail.class),
                    examples = @ExampleObject(name = "Not an image", value = OpenApiExamples.PHOTO_TYPE_ERROR)
            )
    )
    @ApiResponse(
            responseCode = "401",
            description = "The request has no identity from the API gateway",
            content = @Content(mediaType = OpenApiExamples.PROBLEM_JSON,
                    schema = @Schema(implementation = ProblemDetail.class))
    )
    @ApiResponse(
            responseCode = "403",
            description = "The building is not in the token, or a resident asked for an INSPECTION_FINDING photo",
            content = @Content(mediaType = OpenApiExamples.PROBLEM_JSON,
                    schema = @Schema(implementation = ProblemDetail.class))
    )
    @PostMapping("/presigned")
    @ResponseStatus(HttpStatus.CREATED)
    public PhotoUploadResponseDto presignUpload(
            @Parameter(hidden = true) @CurrentGatewayUser GatewayUser user,
            @Valid @RequestBody PhotoUploadRequestDto request
    ) {
        if (request.purpose() == PhotoPurpose.INSPECTION_FINDING) {
            user.requireAdministratorOf(request.buildingId(), UPLOAD_FINDING_PHOTOS);
        } else {
            user.requireMemberOf(request.buildingId());
        }
        PhotoUpload upload = photoUploadService.requestUpload(new RequestPhotoUploadCommand(
                request.buildingId(), request.purpose(), request.contentType(), request.sizeBytes()));
        return new PhotoUploadResponseDto(upload.objectKey(), upload.uploadUrl(), upload.photoUrl(), upload.readUrl(),
                upload.expiresAt(), upload.requiredHeaders());
    }
}
