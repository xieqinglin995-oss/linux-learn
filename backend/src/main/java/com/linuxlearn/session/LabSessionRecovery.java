package com.linuxlearn.session;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.OffsetDateTime;
import java.util.EnumSet;

/** Reconcile records after the single-user runtime has reclaimed old containers. */
@Component
public class LabSessionRecovery {
    private final LabSessionRepository repository;
    private final boolean cleanupOnStart;
    private final OffsetDateTime startupTime = OffsetDateTime.now();

    public LabSessionRecovery(LabSessionRepository repository,
            @Value("${linux-learn.cleanup-on-start:true}") boolean cleanupOnStart) {
        this.repository = repository;
        this.cleanupOnStart = cleanupOnStart;
    }

    @EventListener(ApplicationReadyEvent.class)
    @Transactional
    public void reconcileInterruptedSessions() {
        if (!cleanupOnStart) return;
        var active = EnumSet.of(LabSessionStatus.STARTING, LabSessionStatus.RUNNING, LabSessionStatus.PASSED);
        var interrupted = repository.findByStatusInAndCreatedAtBefore(active, startupTime);
        interrupted.forEach(LabSessionEntity::terminated);
        repository.saveAll(interrupted);
    }
}
