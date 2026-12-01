package com.rumi.maintenance.infrastructure.web;

import com.rumi.maintenance.MaintenanceFixtures;
import org.junit.jupiter.api.Test;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class GatewayUserTest {

    private static final String USER_ID = MaintenanceFixtures.RESIDENT_ID.toString();
    private static final UUID OWN = MaintenanceFixtures.BUILDING_ID;
    private static final UUID OTHER = MaintenanceFixtures.OTHER_BUILDING_ID;

    @Test
    void readsTheUserTheRoleAndTheCommaSeparatedBuildingsOfTheToken() {
        GatewayUser user = GatewayUser.from(USER_ID, "RESIDENT", OWN + ", " + OTHER);

        assertThat(user.userId()).isEqualTo(MaintenanceFixtures.RESIDENT_ID);
        assertThat(user.role()).isEqualTo("RESIDENT");
        assertThat(user.buildingIds()).containsExactlyInAnyOrder(OWN, OTHER);
    }

    @Test
    void withoutAValidIdentityThereIsNoUser() {
        assertThatThrownBy(() -> GatewayUser.from(null, "ADMINISTRATOR", OWN.toString()))
                .isInstanceOf(MissingGatewayIdentityException.class);
        assertThatThrownBy(() -> GatewayUser.from("1-2-3-4-5", "ADMINISTRATOR", OWN.toString()))
                .isInstanceOf(MissingGatewayIdentityException.class);
        assertThatThrownBy(() -> GatewayUser.from(USER_ID, "ADMINISTRATOR", "not-a-building"))
                .isInstanceOf(MissingGatewayIdentityException.class);
    }

    @Test
    void anAdministratorReachesOnlyTheBuildingsOfItsToken() {
        GatewayUser administrator = GatewayUser.from(USER_ID, "ADMINISTRATOR", OWN.toString());

        administrator.requireAdministratorOf(OWN, "manage inspections");
        assertThat(administrator.isMemberOf(OTHER)).isFalse();
        assertThatThrownBy(() -> administrator.requireAdministratorOf(OTHER, "manage inspections"))
                .isInstanceOf(MaintenanceAccessDeniedException.class)
                .hasMessage("You do not belong to building " + OTHER);
    }

    @Test
    void aResidentReportsDamageInItsBuildingButDoesNotManageIt() {
        GatewayUser resident = GatewayUser.from(USER_ID, "RESIDENT", OWN.toString());

        resident.requireMemberOf(OWN);
        assertThatThrownBy(() -> resident.requireAdministratorOf(OWN, "manage inspections"))
                .isInstanceOf(MaintenanceAccessDeniedException.class)
                .hasMessage("Only the building administrator can manage inspections");
    }

    @Test
    void anotherRoleReachesNoBuilding() {
        GatewayUser platform = GatewayUser.from(USER_ID, "PLATFORM_ADMIN", OWN.toString());

        assertThat(platform.isMemberOf(OWN)).isFalse();
        assertThatThrownBy(() -> platform.requireMemberOf(OWN)).isInstanceOf(MaintenanceAccessDeniedException.class);
    }
}
