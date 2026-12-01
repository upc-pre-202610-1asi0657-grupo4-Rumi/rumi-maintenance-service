package com.rumi.maintenance.infrastructure.web;

import java.util.Arrays;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

/**
 * The user that rumi-api-gateway forwards in X-User-Id, X-Role and X-Building-Id after validating the JWT. The rules
 * of T11 (the same in every service):
 * <ul>
 *   <li>no identity, or a malformed one: 401 (the resolver);</li>
 *   <li>a building named by the request (body or query) that is not in the token: 403, checked before reading the
 *       database, so the answer does not tell whether the building exists;</li>
 *   <li>an inspection or a damage report found by its id whose building is not in the token: 404, as if it did not
 *       exist;</li>
 *   <li>only ADMINISTRATOR and RESIDENT reach buildings (403 for any other role, such as a future PLATFORM_ADMIN);
 *       inspections, the damage board and the review of damage reports are for the ADMINISTRATOR of the building
 *       (403); a RESIDENT only reports damage in its buildings.</li>
 * </ul>
 */
record GatewayUser(UUID userId, String role, Set<UUID> buildingIds) {

    static final String USER_ID_HEADER = "X-User-Id";
    static final String ROLE_HEADER = "X-Role";
    static final String BUILDING_IDS_HEADER = "X-Building-Id";
    static final String ADMINISTRATOR = "ADMINISTRATOR";
    static final String RESIDENT = "RESIDENT";

    GatewayUser {
        buildingIds = Set.copyOf(buildingIds);
    }

    static GatewayUser from(String userIdHeader, String roleHeader, String buildingIdsHeader) {
        return new GatewayUser(parseUserId(userIdHeader), roleHeader == null ? "" : roleHeader.trim(),
                parseBuildingIds(buildingIdsHeader));
    }

    /** An ADMINISTRATOR or RESIDENT of that building: 403 otherwise, without reading the database. */
    void requireMemberOf(UUID buildingId) {
        if (!ADMINISTRATOR.equals(role) && !RESIDENT.equals(role)) {
            throw new MaintenanceAccessDeniedException("Only administrators and residents of a building can do this");
        }
        if (!buildingIds.contains(buildingId)) {
            throw new MaintenanceAccessDeniedException("You do not belong to building " + buildingId);
        }
    }

    /** The ADMINISTRATOR of that building. */
    void requireAdministratorOf(UUID buildingId, String action) {
        requireMemberOf(buildingId);
        if (!ADMINISTRATOR.equals(role)) {
            throw new MaintenanceAccessDeniedException("Only the building administrator can " + action);
        }
    }

    /** Whether a resource of that building may be shown to the user (otherwise it answers 404). */
    boolean isMemberOf(UUID buildingId) {
        return (ADMINISTRATOR.equals(role) || RESIDENT.equals(role)) && buildingIds.contains(buildingId);
    }

    private static UUID parseUserId(String header) {
        if (header == null || header.isBlank()) {
            throw new MissingGatewayIdentityException();
        }
        try {
            UUID userId = UUID.fromString(header.trim());
            if (!userId.toString().equalsIgnoreCase(header.trim())) {
                throw new MissingGatewayIdentityException();
            }
            return userId;
        } catch (IllegalArgumentException malformed) {
            throw new MissingGatewayIdentityException();
        }
    }

    private static Set<UUID> parseBuildingIds(String header) {
        if (header == null || header.isBlank()) {
            return Set.of();
        }
        try {
            return Arrays.stream(header.split(","))
                    .map(String::trim)
                    .filter(value -> !value.isEmpty())
                    .map(UUID::fromString)
                    .collect(Collectors.toUnmodifiableSet());
        } catch (IllegalArgumentException malformed) {
            throw new MissingGatewayIdentityException();
        }
    }
}
