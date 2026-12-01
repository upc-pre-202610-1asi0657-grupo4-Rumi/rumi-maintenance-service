package com.rumi.maintenance.infrastructure.web;

import com.rumi.maintenance.MaintenanceFixtures;
import com.rumi.maintenance.application.DamageReportApplicationService;
import com.rumi.maintenance.application.InspectionApplicationService;
import com.rumi.maintenance.domain.model.Inspection;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import java.time.LocalDate;
import java.util.UUID;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * T11: inspections and damage reports only within the buildings of the token (X-Building-Id). Each test was written
 * against the code before the fix and failed there: the service checked only the role, an administrator reached
 * every building, and requests without identity were served.
 */
@WebMvcTest({DamageReportController.class, InspectionController.class})
@Import({DamageReportDtoMapper.class, InspectionDtoMapper.class, FakePhotoStorageOfTheTests.class})
class MaintenanceAuthorizationTest {

    private static final UUID ADMIN_ID = UUID.fromString("c1d2e3f4-a5b6-4c7d-8e9f-0a1b2c3d4e5f");
    private static final UUID OWN = MaintenanceFixtures.BUILDING_ID;
    private static final UUID OTHER = MaintenanceFixtures.OTHER_BUILDING_ID;
    private static final String FINDING = "{\"notes\":\"Crack\",\"severity\":\"LOW\","
            + "\"photoUrl\":\"https://storage.example.com/a.jpg\",\"photoTakenAt\":\"2026-11-20T15:50:00Z\"}";
    private static final String REVIEW = "{\"severity\":\"LOW\",\"status\":\"UNDER_REVIEW\"}";

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private DamageReportApplicationService damageReportService;

    @MockitoBean
    private InspectionApplicationService inspectionService;

    @Test
    void withoutIdentityEveryRouteAnswersUnauthorized() throws Exception {
        UUID id = UUID.randomUUID();
        mockMvc.perform(json(post("/api/v1/damage-reports"), report(OWN))).andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/v1/damage-reports/board").param("buildingId", OWN.toString()))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(json(patch("/api/v1/damage-reports/{id}/review", id), REVIEW))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(json(post("/api/v1/inspections"), inspection(OWN))).andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/v1/inspections").param("buildingId", OWN.toString()))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(patch("/api/v1/inspections/{id}/start", id)).andExpect(status().isUnauthorized());
        mockMvc.perform(json(post("/api/v1/inspections/{id}/findings", id), FINDING))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(patch("/api/v1/inspections/{id}/complete", id)).andExpect(status().isUnauthorized());
        verifyNoInteractions(damageReportService, inspectionService);
    }

    @Test
    void anAdministratorCannotReachABuildingThatIsNotInItsToken() throws Exception {
        mockMvc.perform(as("ADMINISTRATOR", json(post("/api/v1/damage-reports"), report(OTHER))))
                .andExpect(status().isForbidden());
        mockMvc.perform(as("ADMINISTRATOR", get("/api/v1/damage-reports/board").param("buildingId", OTHER.toString())))
                .andExpect(status().isForbidden());
        mockMvc.perform(as("ADMINISTRATOR", json(post("/api/v1/inspections"), inspection(OTHER))))
                .andExpect(status().isForbidden());
        mockMvc.perform(as("ADMINISTRATOR", get("/api/v1/inspections").param("buildingId", OTHER.toString())))
                .andExpect(status().isForbidden());
        verifyNoInteractions(damageReportService, inspectionService);
    }

    @Test
    void anInspectionOfAnotherBuildingIsNotFoundAndIsNotChanged() throws Exception {
        Inspection theirs = Inspection.schedule(UUID.randomUUID(), OTHER, "Ing. Carla Mendoza",
                MaintenanceFixtures.NEXT_WEEK, MaintenanceFixtures.TODAY, MaintenanceFixtures.NOW);
        when(inspectionService.getInspection(theirs.getId())).thenReturn(theirs);

        mockMvc.perform(as("ADMINISTRATOR", patch("/api/v1/inspections/{id}/start", theirs.getId())))
                .andExpect(status().isNotFound());
        mockMvc.perform(as("ADMINISTRATOR", json(post("/api/v1/inspections/{id}/findings", theirs.getId()), FINDING)))
                .andExpect(status().isNotFound());
        mockMvc.perform(as("ADMINISTRATOR", patch("/api/v1/inspections/{id}/complete", theirs.getId())))
                .andExpect(status().isNotFound());
        verify(inspectionService, never()).startInspection(any());
        verify(inspectionService, never()).recordFinding(any());
        verify(inspectionService, never()).completeInspection(any());
    }

    @Test
    void aDamageReportOfAnotherBuildingIsNotFoundAndIsNotReviewed() throws Exception {
        var theirs = MaintenanceFixtures.reportedDamage(OTHER, "FLOOR-1", MaintenanceFixtures.NOW);
        when(damageReportService.getDamageReport(theirs.getId())).thenReturn(theirs);

        mockMvc.perform(as("ADMINISTRATOR", json(patch("/api/v1/damage-reports/{id}/review", theirs.getId()), REVIEW)))
                .andExpect(status().isNotFound());
        verify(damageReportService, never()).reviewDamageReport(any());
    }

    @Test
    void aResidentReportsDamageInItsBuildingButDoesNotReviewIt() throws Exception {
        var own = MaintenanceFixtures.reportedDamage(OWN, "FLOOR-2", MaintenanceFixtures.NOW);
        when(damageReportService.reportDamage(any())).thenReturn(own);
        when(damageReportService.getDamageReport(own.getId())).thenReturn(own);

        mockMvc.perform(as("RESIDENT", json(post("/api/v1/damage-reports"), report(OWN))))
                .andExpect(status().isCreated());
        mockMvc.perform(as("RESIDENT", json(patch("/api/v1/damage-reports/{id}/review", own.getId()), REVIEW)))
                .andExpect(status().isForbidden());
        verify(damageReportService, never()).reviewDamageReport(any());
    }

    @Test
    void anotherRoleReachesNoBuilding() throws Exception {
        mockMvc.perform(as("PLATFORM_ADMIN", json(post("/api/v1/damage-reports"), report(OWN))))
                .andExpect(status().isForbidden());
        mockMvc.perform(as("PLATFORM_ADMIN", get("/api/v1/inspections").param("buildingId", OWN.toString())))
                .andExpect(status().isForbidden());
    }

    private static MockHttpServletRequestBuilder as(String role, MockHttpServletRequestBuilder request) {
        return request.header("X-User-Id", ADMIN_ID.toString()).header("X-Role", role)
                .header("X-Building-Id", OWN.toString());
    }

    private static MockHttpServletRequestBuilder json(MockHttpServletRequestBuilder request, String body) {
        return request.contentType(MediaType.APPLICATION_JSON).content(body);
    }

    private static String report(UUID buildingId) {
        return "{\"buildingId\":\"" + buildingId + "\",\"description\":\"Crack in the wall\",\"zone\":\"FLOOR-2\","
                + "\"photoUrl\":\"https://storage.example.com/a.jpg\",\"photoTakenAt\":\"2026-11-20T15:50:00Z\"}";
    }

    private static String inspection(UUID buildingId) {
        return "{\"buildingId\":\"" + buildingId + "\",\"engineerName\":\"Ing. Carla Mendoza\",\"scheduledDate\":\""
                + LocalDate.parse("2026-11-27") + "\"}";
    }
}
