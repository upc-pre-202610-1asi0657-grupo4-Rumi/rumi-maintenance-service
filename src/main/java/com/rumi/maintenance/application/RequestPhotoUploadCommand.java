package com.rumi.maintenance.application;

import java.util.UUID;

/**
 * A client asks where to upload a photo of a building (F2). The service never receives the file: it answers with a
 * presigned URL and the client sends the image straight to the file storage.
 *
 * @param buildingId  building the photo belongs to; it is part of the object key
 * @param purpose     what the photo documents
 * @param contentType MIME type the client will send (image/jpeg, image/png or image/webp)
 * @param sizeBytes   exact size of the file the client will send, in bytes
 */
public record RequestPhotoUploadCommand(UUID buildingId, PhotoPurpose purpose, String contentType, long sizeBytes) {
}
