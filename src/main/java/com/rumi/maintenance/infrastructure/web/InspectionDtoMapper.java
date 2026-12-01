package com.rumi.maintenance.infrastructure.web;

import com.rumi.maintenance.application.PhotoUploadApplicationService;
import com.rumi.maintenance.domain.model.Inspection;
import com.rumi.maintenance.domain.model.InspectionFinding;
import com.rumi.maintenance.infrastructure.web.dto.InspectionFindingResponseDto;
import com.rumi.maintenance.infrastructure.web.dto.InspectionResponseDto;
import org.springframework.stereotype.Component;

@Component
public class InspectionDtoMapper {

    private final PhotoUploadApplicationService photos;

    public InspectionDtoMapper(PhotoUploadApplicationService photos) {
        this.photos = photos;
    }

    public InspectionResponseDto toResponse(Inspection inspection) {
        return new InspectionResponseDto(
                inspection.getId(),
                inspection.getBuildingId(),
                inspection.getEngineerName(),
                inspection.getScheduledDate(),
                inspection.getStatus(),
                inspection.highestSeverity(),
                inspection.getCreatedAt(),
                inspection.getStartedAt(),
                inspection.getCompletedAt(),
                inspection.getFindings().stream()
                        .map(finding -> toResponse(inspection, finding))
                        .toList()
        );
    }

    private InspectionFindingResponseDto toResponse(Inspection inspection, InspectionFinding finding) {
        return new InspectionFindingResponseDto(
                finding.getId(),
                finding.getNotes(),
                finding.getSeverity(),
                photos.readableUrl(inspection.getBuildingId(), finding.getEvidence().url()),
                finding.getEvidence().takenAt(),
                finding.getRecordedAt()
        );
    }
}
