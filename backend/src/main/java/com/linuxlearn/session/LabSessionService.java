package com.linuxlearn.session;

import com.linuxlearn.course.CourseCatalog.CheckDefinition;
import com.linuxlearn.course.CourseCatalog.LabDefinition;
import com.linuxlearn.course.CourseCatalog.TaskDefinition;
import com.linuxlearn.course.CourseService;
import com.linuxlearn.runtime.CommandResult;
import com.linuxlearn.runtime.LabRuntime;
import com.linuxlearn.session.SessionDtos.CheckItemResult;
import com.linuxlearn.session.SessionDtos.LabCheckResponse;
import com.linuxlearn.session.SessionDtos.SessionResponse;
import com.linuxlearn.session.SessionDtos.TaskCheckResult;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.io.IOException;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.UUID;

@Service
public class LabSessionService {
    private final LabSessionRepository repository;
    private final CourseService courseService;
    private final LabRuntime runtime;

    public LabSessionService(
            LabSessionRepository repository,
            CourseService courseService,
            LabRuntime runtime) {
        this.repository = repository;
        this.courseService = courseService;
        this.runtime = runtime;
    }

    @Transactional
    public SessionResponse start(String labId) {
        LabDefinition lab = courseService.getLab(labId);
        UUID id = UUID.randomUUID();
        int timeoutSeconds = lab.timeoutSeconds() == null ? 1800 : lab.timeoutSeconds();
        LabSessionEntity entity = LabSessionEntity.starting(
                id, labId, OffsetDateTime.now().plusSeconds(timeoutSeconds));
        repository.save(entity);

        try {
            String containerId = runtime.create(id.toString(), lab.image());
            entity.running(containerId);
            return SessionResponse.from(repository.save(entity));
        } catch (RuntimeException exception) {
            entity.failed();
            repository.save(entity);
            throw exception;
        }
    }

    @Transactional(readOnly = true)
    public SessionResponse get(UUID id) {
        return SessionResponse.from(getEntity(id));
    }

    @Transactional
    public LabCheckResponse check(UUID id) {
        LabSessionEntity session = getActiveEntity(id);
        LabDefinition lab = courseService.getLab(session.getLabId());
        List<TaskCheckResult> taskResults = new ArrayList<>();

        for (TaskDefinition task : lab.tasks()) {
            List<CheckItemResult> checkResults = task.checks().stream()
                    .map(check -> runCheck(session.getContainerId(), check))
                    .toList();
            boolean taskPassed = checkResults.stream().allMatch(CheckItemResult::passed);
            taskResults.add(new TaskCheckResult(task.id(), task.title(), taskPassed, checkResults));
        }

        boolean passed = taskResults.stream().allMatch(TaskCheckResult::passed);
        if (passed) {
            session.passed();
            repository.save(session);
        }
        return new LabCheckResponse(passed, taskResults);
    }

    @Transactional
    public SessionResponse reset(UUID id) {
        LabSessionEntity session = getActiveEntity(id);
        LabDefinition lab = courseService.getLab(session.getLabId());
        runtime.destroy(session.getContainerId());
        String containerId = runtime.create(id.toString(), lab.image());
        session.running(containerId);
        int timeoutSeconds = lab.timeoutSeconds() == null ? 1800 : lab.timeoutSeconds();
        session.renewDeadline(OffsetDateTime.now().plusSeconds(timeoutSeconds));
        return SessionResponse.from(repository.save(session));
    }

    @Transactional
    public void terminate(UUID id) {
        LabSessionEntity session = getEntity(id);
        runtime.destroy(session.getContainerId());
        session.terminated();
        repository.save(session);
    }

    @Transactional(readOnly = true)
    public Process openTerminal(UUID id) throws IOException {
        LabSessionEntity session = getActiveEntity(id);
        return runtime.openTerminal(session.getContainerId());
    }

    @Scheduled(fixedDelay = 60_000)
    @Transactional
    public void cleanupExpired() {
        var active = EnumSet.of(LabSessionStatus.STARTING, LabSessionStatus.RUNNING, LabSessionStatus.PASSED);
        repository.findByStatusInAndExpiresAtBefore(active, OffsetDateTime.now())
                .forEach(session -> {
                    runtime.destroy(session.getContainerId());
                    session.terminated();
                    repository.save(session);
                });
    }

    private CheckItemResult runCheck(String containerId, CheckDefinition check) {
        CommandResult result;
        String expected = check.expected();
        String actual;

        switch (check.type()) {
            case "directory_exists" -> {
                result = runtime.execute(containerId, List.of("test", "-d", check.path()));
                actual = result.exitCode() == 0 ? "目录存在" : "目录不存在";
            }
            case "file_exists" -> {
                result = runtime.execute(containerId, List.of("test", "-f", check.path()));
                actual = result.exitCode() == 0 ? "文件存在" : "文件不存在";
            }
            case "file_contains" -> {
                result = runtime.execute(containerId,
                        List.of("grep", "-F", "-q", "--", check.expected(), check.path()));
                actual = result.exitCode() == 0 ? "已找到目标文本" : "未找到目标文本";
            }
            case "permission_equals" -> {
                result = runtime.execute(containerId, List.of("stat", "-c", "%a", check.path()));
                actual = result.output().trim();
                if (result.exitCode() == 0 && actual.equals(check.expected())) {
                    result = new CommandResult(0, actual);
                } else {
                    result = new CommandResult(1, actual);
                }
            }
            case "command_exit_zero" -> {
                if (check.command() == null || check.command().isEmpty()) {
                    return new CheckItemResult(check.label(), false, "退出码 0", "验证命令为空");
                }
                result = runtime.execute(containerId, check.command());
                expected = "退出码 0";
                actual = result.exitCode() == 0 ? "退出码 0" : "退出码 " + result.exitCode();
            }
            default -> {
                return new CheckItemResult(check.label(), false, expected, "未知验证类型: " + check.type());
            }
        }

        return new CheckItemResult(
                check.label(),
                result.exitCode() == 0,
                expected,
                actual.isBlank() ? result.output() : actual);
    }

    private LabSessionEntity getEntity(UUID id) {
        return repository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("实验会话不存在: " + id));
    }

    private LabSessionEntity getActiveEntity(UUID id) {
        LabSessionEntity entity = getEntity(id);
        if (entity.getStatus() != LabSessionStatus.RUNNING
                && entity.getStatus() != LabSessionStatus.PASSED) {
            throw new IllegalStateException("实验会话当前不可用: " + entity.getStatus());
        }
        if (entity.getExpiresAt().isBefore(OffsetDateTime.now())) {
            throw new IllegalStateException("实验会话已过期");
        }
        return entity;
    }
}
