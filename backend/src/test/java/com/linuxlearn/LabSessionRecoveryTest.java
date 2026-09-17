package com.linuxlearn;

import com.linuxlearn.session.*;
import org.junit.jupiter.api.Test;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

class LabSessionRecoveryTest {
    @Test
    void restartTerminatesOldRecordsWhenContainerCleanupEnabled() {
        var repository = mock(LabSessionRepository.class);
        var entity = LabSessionEntity.starting(UUID.randomUUID(), "file-content", OffsetDateTime.now().plusMinutes(30));
        entity.running("old-container");
        when(repository.findByStatusInAndCreatedAtBefore(any(), any())).thenReturn(List.of(entity));
        new LabSessionRecovery(repository, true).reconcileInterruptedSessions();
        assertThat(entity.getStatus()).isEqualTo(LabSessionStatus.TERMINATED);
        assertThat(entity.getCompletedAt()).isNotNull();
        verify(repository).saveAll(List.of(entity));
    }

    @Test
    void disabledContainerCleanupDoesNotInvalidateRecords() {
        var repository = mock(LabSessionRepository.class);
        new LabSessionRecovery(repository, false).reconcileInterruptedSessions();
        verifyNoInteractions(repository);
    }
}
