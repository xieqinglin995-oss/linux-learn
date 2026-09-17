package com.linuxlearn.session;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.OffsetDateTime;
import java.util.UUID;

@Entity
@Table(name = "lab_session")
public class LabSessionEntity {
    @Id
    private UUID id;

    @Column(name = "lab_id", nullable = false)
    private String labId;

    @Column(name = "container_id")
    private String containerId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private LabSessionStatus status;

    @Column(name = "created_at", nullable = false)
    private OffsetDateTime createdAt;

    @Column(name = "expires_at", nullable = false)
    private OffsetDateTime expiresAt;

    @Column(name = "completed_at")
    private OffsetDateTime completedAt;

    protected LabSessionEntity() {
    }

    public static LabSessionEntity starting(UUID id, String labId, OffsetDateTime expiresAt) {
        LabSessionEntity entity = new LabSessionEntity();
        entity.id = id;
        entity.labId = labId;
        entity.status = LabSessionStatus.STARTING;
        entity.createdAt = OffsetDateTime.now();
        entity.expiresAt = expiresAt;
        return entity;
    }

    public UUID getId() { return id; }
    public String getLabId() { return labId; }
    public String getContainerId() { return containerId; }
    public LabSessionStatus getStatus() { return status; }
    public OffsetDateTime getCreatedAt() { return createdAt; }
    public OffsetDateTime getExpiresAt() { return expiresAt; }
    public OffsetDateTime getCompletedAt() { return completedAt; }

    public void running(String containerId) {
        this.containerId = containerId;
        this.status = LabSessionStatus.RUNNING;
        this.completedAt = null;
    }

    public void renewDeadline(OffsetDateTime expiresAt) {
        this.expiresAt = expiresAt;
    }

    public void failed() {
        this.status = LabSessionStatus.FAILED;
    }

    public void passed() {
        this.status = LabSessionStatus.PASSED;
        this.completedAt = OffsetDateTime.now();
    }

    public void terminated() {
        this.status = LabSessionStatus.TERMINATED;
        this.completedAt = OffsetDateTime.now();
    }
}
