package com.linuxlearn;

import com.linuxlearn.course.CourseService;
import com.linuxlearn.runtime.LabRuntime;
import com.linuxlearn.runtime.CommandResult;
import com.linuxlearn.session.LabSessionEntity;
import com.linuxlearn.session.LabSessionRepository;
import com.linuxlearn.session.LabSessionService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.OffsetDateTime;
import java.util.Optional;
import java.util.UUID;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

class LabSessionServiceTest {
    private final LabSessionRepository repository = mock(LabSessionRepository.class);
    private final LabRuntime runtime = mock(LabRuntime.class);
    private LabSessionService service;

    @BeforeEach
    void setup() throws Exception {
        CourseService courses = new CourseService();
        var load = CourseService.class.getDeclaredMethod("loadCatalog");
        load.setAccessible(true);
        load.invoke(courses);
        service = new LabSessionService(repository, courses, runtime);
        when(repository.save(any())).thenAnswer(call -> call.getArgument(0));
    }

    @Test
    void resetRenewsDeadlineAndClearsPreviousCompletion() {
        var entity = LabSessionEntity.starting(UUID.randomUUID(), "directory-permission", OffsetDateTime.now().plusSeconds(30));
        entity.running("old-container");
        entity.passed();
        when(repository.findById(entity.getId())).thenReturn(Optional.of(entity));
        when(runtime.create(entity.getId().toString(), "linux-learn/lab-basic:v1")).thenReturn("new-container");
        service.reset(entity.getId());
        assertThat(entity.getCompletedAt()).isNull();
        assertThat(entity.getExpiresAt()).isAfter(OffsetDateTime.now().plusMinutes(29));
        verify(runtime).destroy("old-container");
    }

    @Test
    void terminatedSessionCannotBeResurrectedByReset() {
        var entity = LabSessionEntity.starting(UUID.randomUUID(), "directory-permission", OffsetDateTime.now().plusMinutes(30));
        entity.running("old-container");
        entity.terminated();
        when(repository.findById(entity.getId())).thenReturn(Optional.of(entity));
        assertThatThrownBy(() -> service.reset(entity.getId())).isInstanceOf(IllegalStateException.class);
        verifyNoInteractions(runtime);
    }

    @Test
    void expiredSessionCannotOpenTerminalOrReset() {
        var entity = LabSessionEntity.starting(UUID.randomUUID(), "directory-permission", OffsetDateTime.now().minusSeconds(1));
        entity.running("expired-container");
        when(repository.findById(entity.getId())).thenReturn(Optional.of(entity));
        assertThatThrownBy(() -> service.openTerminal(entity.getId())).isInstanceOf(IllegalStateException.class);
        assertThatThrownBy(() -> service.reset(entity.getId())).isInstanceOf(IllegalStateException.class);
        verifyNoInteractions(runtime);
    }

    @Test
    void failedPermissionCheckShowsExpectedAndActual() {
        var entity = LabSessionEntity.starting(UUID.randomUUID(), "directory-permission", OffsetDateTime.now().plusMinutes(30));
        entity.running("container");
        when(repository.findById(entity.getId())).thenReturn(Optional.of(entity));
        when(runtime.execute("container", List.of("test", "-d", "/workspace/project"))).thenReturn(new CommandResult(0, ""));
        when(runtime.execute("container", List.of("stat", "-c", "%a", "/workspace/project"))).thenReturn(new CommandResult(0, "777"));
        var response = service.check(entity.getId());
        assertThat(response.passed()).isFalse();
        var checks = response.tasks().get(0).checks();
        assertThat(checks.get(0).passed()).isTrue();
        assertThat(checks.get(1).passed()).isFalse();
        assertThat(checks.get(1).expected()).isEqualTo("750");
        assertThat(checks.get(1).actual()).isEqualTo("777");
    }
}
