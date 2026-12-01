package com.rumi.maintenance.infrastructure.web;

import com.rumi.maintenance.MaintenanceFixtures;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import java.util.UUID;

import static org.hamcrest.Matchers.matchesPattern;
import static org.hamcrest.Matchers.startsWith;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(PhotoUploadController.class)
@Import(FakePhotoStorageOfTheTests.class)
class PhotoUploadControllerTest {

    private static final UUID BUILDING_ID = MaintenanceFixtures.BUILDING_ID;
    private static final UUID OTHER_BUILDING_ID = MaintenanceFixtures.OTHER_BUILDING_ID;
    private static final UUID RESIDENT_ID = MaintenanceFixtures.RESIDENT_ID;
    private static final String PATH = "/api/v1/uploads/presigned";

    @Autowired
    private MockMvc mockMvc;

    private static String request(String purpose, String contentType, long sizeBytes) {
        return """
                {"buildingId":"%s","purpose":"%s","contentType":"%s","sizeBytes":%d}"""
                .formatted(BUILDING_ID, purpose, contentType, sizeBytes);
    }

    @Test
    void aResidentGetsAnUploadUrlForThePhotoOfADamage() throws Exception {
        mockMvc.perform(post(PATH)
                        .header("X-User-Id", RESIDENT_ID.toString())
                        .header("X-Role", "RESIDENT")
                        .header("X-Building-Id", BUILDING_ID.toString())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(request("DAMAGE_REPORT", "image/jpeg", 245_760)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.objectKey").value(matchesPattern(
                        "buildings/" + BUILDING_ID + "/damage-reports/[0-9a-f-]{36}\\.jpg")))
                .andExpect(jsonPath("$.uploadUrl").value(startsWith("https://photos.rumi.invalid/buildings/")))
                .andExpect(jsonPath("$.photoUrl").value(matchesPattern(
                        "https://photos\\.rumi\\.invalid/buildings/" + BUILDING_ID + "/damage-reports/.+\\.jpg")))
                .andExpect(jsonPath("$.readUrl").value(startsWith("https://photos.rumi.invalid/buildings/")))
                .andExpect(jsonPath("$.expiresAt").value("2026-11-20T16:05:00Z"))
                .andExpect(jsonPath("$.headers['Content-Type']").value("image/jpeg"));
    }

    @Test
    void theAdministratorGetsAnUploadUrlForThePhotoOfAFinding() throws Exception {
        mockMvc.perform(post(PATH)
                        .header("X-User-Id", UUID.randomUUID().toString())
                        .header("X-Role", "ADMINISTRATOR")
                        .header("X-Building-Id", BUILDING_ID.toString())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(request("INSPECTION_FINDING", "image/png", 1_000)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.objectKey").value(matchesPattern(
                        "buildings/" + BUILDING_ID + "/inspection-findings/[0-9a-f-]{36}\\.png")));
    }

    @Test
    void aResidentCannotUploadThePhotoOfAFinding() throws Exception {
        mockMvc.perform(post(PATH)
                        .header("X-User-Id", RESIDENT_ID.toString())
                        .header("X-Role", "RESIDENT")
                        .header("X-Building-Id", BUILDING_ID.toString())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(request("INSPECTION_FINDING", "image/jpeg", 1_000)))
                .andExpect(status().isForbidden())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.detail")
                        .value("Only the building administrator can upload photos of inspection findings"));
    }

    @Test
    void aBuildingThatIsNotInTheTokenIsForbidden() throws Exception {
        mockMvc.perform(post(PATH)
                        .header("X-User-Id", RESIDENT_ID.toString())
                        .header("X-Role", "RESIDENT")
                        .header("X-Building-Id", OTHER_BUILDING_ID.toString())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(request("DAMAGE_REPORT", "image/jpeg", 1_000)))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.detail").value("You do not belong to building " + BUILDING_ID));
    }

    @Test
    void thePlatformStaffCannotUploadPhotosOfABuilding() throws Exception {
        mockMvc.perform(post(PATH)
                        .header("X-User-Id", UUID.randomUUID().toString())
                        .header("X-Role", "PLATFORM_ADMIN")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(request("DAMAGE_REPORT", "image/jpeg", 1_000)))
                .andExpect(status().isForbidden());
    }

    @Test
    void withoutTheIdentityOfTheGatewayItIsUnauthorized() throws Exception {
        mockMvc.perform(post(PATH)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(request("DAMAGE_REPORT", "image/jpeg", 1_000)))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void rejectsAFileThatIsNotAnImageOrIsTooLarge() throws Exception {
        mockMvc.perform(post(PATH)
                        .header("X-User-Id", RESIDENT_ID.toString())
                        .header("X-Role", "RESIDENT")
                        .header("X-Building-Id", BUILDING_ID.toString())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(request("DAMAGE_REPORT", "image/gif", 1_000)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").value("The photo must be image/jpeg, image/png or image/webp"));

        mockMvc.perform(post(PATH)
                        .header("X-User-Id", RESIDENT_ID.toString())
                        .header("X-Role", "RESIDENT")
                        .header("X-Building-Id", BUILDING_ID.toString())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(request("DAMAGE_REPORT", "image/jpeg", 5L * 1024 * 1024 + 1)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").value("The photo must have at most 5242880 bytes"));
    }

    @Test
    void rejectsAMissingFieldOrAnUnknownPurpose() throws Exception {
        mockMvc.perform(post(PATH)
                        .header("X-User-Id", RESIDENT_ID.toString())
                        .header("X-Role", "RESIDENT")
                        .header("X-Building-Id", BUILDING_ID.toString())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"buildingId\":\"" + BUILDING_ID + "\",\"purpose\":\"DAMAGE_REPORT\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.contentType").exists())
                .andExpect(jsonPath("$.errors.sizeBytes").exists());

        mockMvc.perform(post(PATH)
                        .header("X-User-Id", RESIDENT_ID.toString())
                        .header("X-Role", "RESIDENT")
                        .header("X-Building-Id", BUILDING_ID.toString())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(request("AVATAR", "image/jpeg", 1_000)))
                .andExpect(status().isBadRequest());
    }
}
