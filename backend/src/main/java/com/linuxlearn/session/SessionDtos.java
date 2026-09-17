package com.linuxlearn.session;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;

public final class SessionDtos {
    private SessionDtos() {
    }

    public record SessionResponse(
            UUID id,
            String labId,
            LabSessionStatus status,
            OffsetDateTime createdAt,
            OffsetDateTime expiresAt) {
        static SessionResponse from(LabSessionEntity entity) {
            return new SessionResponse(
                    entity.getId(), entity.getLabId(), entity.getStatus(),
                    entity.getCreatedAt(), entity.getExpiresAt());
        }
    }

    public record CheckItemResult(
            String label,
            boolean passed,
            String expected,
            String actual) {
    }

    public record TaskCheckResult(
            String taskId,
            String title,
            boolean passed,
            List<CheckItemResult> checks) {
    }

    public record LabCheckResponse(
            boolean passed,
            List<TaskCheckResult> tasks) {
    }
}

