package com.rumi.maintenance.application;

/**
 * A photo upload or a photo reference that the service does not accept (400): a type that is not an image, a file
 * too large or empty, or a photo uploaded for another building.
 */
public class InvalidPhotoException extends IllegalArgumentException {

    public InvalidPhotoException(String message) {
        super(message);
    }
}
