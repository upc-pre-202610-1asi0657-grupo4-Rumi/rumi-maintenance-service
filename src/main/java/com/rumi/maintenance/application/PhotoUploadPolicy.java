package com.rumi.maintenance.application;

import java.time.Duration;

/**
 * Limits of the photo uploads.
 *
 * @param maxSizeBytes largest photo accepted, in bytes
 * @param uploadTtl    how long an upload URL is valid (5 minutes in the configuration)
 * @param readTtl      how long a read URL is valid
 */
public record PhotoUploadPolicy(long maxSizeBytes, Duration uploadTtl, Duration readTtl) {

    public PhotoUploadPolicy {
        if (maxSizeBytes <= 0) {
            throw new IllegalArgumentException("The maximum photo size must be positive");
        }
        if (uploadTtl == null || uploadTtl.isNegative() || uploadTtl.isZero()) {
            throw new IllegalArgumentException("The upload URL must be valid for a positive time");
        }
        if (readTtl == null || readTtl.isNegative() || readTtl.isZero()) {
            throw new IllegalArgumentException("The read URL must be valid for a positive time");
        }
    }
}
