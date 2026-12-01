package com.rumi.maintenance.application;

import com.rumi.maintenance.MaintenanceFixtures;
import com.rumi.maintenance.domain.model.Inspection;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.ZoneId;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The clock has nanoseconds, as Instant.now() gives on Linux, and PostgreSQL keeps microseconds: what Maintenance
 * stores has to come out of the service without a fraction of a second.
 */
class InspectionTimestampsTest {

    @Test
    void theStoredInstantsHaveNoFractionOfASecond() {
        InspectionApplicationService service = new InspectionApplicationService(new InMemoryInspectionRepository(),
                new InMemoryDamageReportRepository(),
                Clock.fixed(MaintenanceFixtures.NOW.plusNanos(122_094_500), ZoneId.of("America/Lima")));

        Inspection inspection = service.scheduleInspection(new ScheduleInspectionCommand(
                MaintenanceFixtures.BUILDING_ID, "Ing. Carla Mendoza", MaintenanceFixtures.NEXT_WEEK, null));

        assertThat(inspection.getCreatedAt()).isEqualTo(MaintenanceFixtures.NOW);
    }
}
