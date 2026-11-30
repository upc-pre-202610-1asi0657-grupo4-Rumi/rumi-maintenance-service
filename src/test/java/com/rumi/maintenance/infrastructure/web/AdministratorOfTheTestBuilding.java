package com.rumi.maintenance.infrastructure.web;

import com.rumi.maintenance.MaintenanceFixtures;
import org.springframework.boot.test.autoconfigure.web.servlet.MockMvcBuilderCustomizer;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;

import java.util.UUID;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;

/**
 * Every request of the test carries the headers that rumi-api-gateway sets for the administrator of the test
 * building (T11 rejects requests without them); a test overrides one by sending it. The authorization itself is
 * tested in MaintenanceAuthorizationTest.
 */
@TestConfiguration(proxyBeanMethods = false)
class AdministratorOfTheTestBuilding {

    static final UUID ADMINISTRATOR_ID = UUID.fromString("c1d2e3f4-a5b6-4c7d-8e9f-0a1b2c3d4e5f");

    @Bean
    MockMvcBuilderCustomizer gatewayHeaders() {
        return builder -> builder.defaultRequest(get("/")
                .header("X-User-Id", ADMINISTRATOR_ID.toString())
                .header("X-Role", "ADMINISTRATOR")
                .header("X-Building-Id", MaintenanceFixtures.BUILDING_ID.toString()));
    }
}
