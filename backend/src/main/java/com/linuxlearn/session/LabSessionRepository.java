package com.linuxlearn.session;

import org.springframework.data.jpa.repository.JpaRepository;

import java.time.OffsetDateTime;
import java.util.Collection;
import java.util.List;
import java.util.UUID;

public interface LabSessionRepository extends JpaRepository<LabSessionEntity, UUID> {
    List<LabSessionEntity> findByStatusInAndCreatedAtBefore(
            Collection<LabSessionStatus> statuses,
            OffsetDateTime createdAt);

    List<LabSessionEntity> findByStatusInAndExpiresAtBefore(
            Collection<LabSessionStatus> statuses,
            OffsetDateTime expiresAt);
}
