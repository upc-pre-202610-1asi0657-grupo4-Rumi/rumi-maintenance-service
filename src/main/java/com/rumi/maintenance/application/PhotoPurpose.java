package com.rumi.maintenance.application;

/**
 * What a photo is uploaded for. It decides the folder of the object in the file storage and who may upload it: any
 * member of the building documents a damage report (US21); only the administrator documents an inspection finding
 * (US18).
 */
public enum PhotoPurpose {

    DAMAGE_REPORT("damage-reports"),
    INSPECTION_FINDING("inspection-findings");

    private final String folder;

    PhotoPurpose(String folder) {
        this.folder = folder;
    }

    public String folder() {
        return folder;
    }
}
