package com.linuxlearn.runtime;

import jakarta.annotation.PostConstruct;
import jakarta.annotation.PreDestroy;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.concurrent.TimeUnit;

@Component
public class DockerCliLabRuntime implements LabRuntime {
    private static final Logger log = LoggerFactory.getLogger(DockerCliLabRuntime.class);

    private final String dockerCommand;
    private final boolean cleanupOnStart;

    public DockerCliLabRuntime(
            @Value("${linux-learn.docker-command:docker}") String dockerCommand,
            @Value("${linux-learn.cleanup-on-start:true}") boolean cleanupOnStart) {
        this.dockerCommand = dockerCommand;
        this.cleanupOnStart = cleanupOnStart;
    }

    @PostConstruct
    void initialize() {
        CommandResult version = run(Duration.ofSeconds(10), "version", "--format", "{{.Server.Version}}");
        if (version.exitCode() != 0) {
            log.warn("Docker 当前不可用，启动实验时将返回错误：{}", version.output());
            return;
        }
        log.info("已连接 Docker Engine {}", version.output().trim());
        if (cleanupOnStart) {
            cleanupManagedContainers();
        }
    }

    @PreDestroy
    void shutdown() {
        if (cleanupOnStart) {
            cleanupManagedContainers();
        }
    }

    @Override
    public String create(String sessionId, String image) {
        CommandResult imageCheck = run(Duration.ofSeconds(10), "image", "inspect", image);
        if (imageCheck.exitCode() != 0) {
            throw new IllegalStateException("实验镜像不存在，请先构建镜像: " + image);
        }

        String safeSuffix = sessionId.replace("-", "").substring(0, 12);
        String name = "linux-learn-" + safeSuffix;
        CommandResult created = run(Duration.ofSeconds(20),
                "create",
                "--name", name,
                "--label", "linux-learn.managed=true",
                "--label", "linux-learn.session-id=" + sessionId,
                "--network", "none",
                "--memory", "256m",
                "--cpus", "0.50",
                "--pids-limit", "128",
                "--security-opt", "no-new-privileges:true",
                image,
                "sleep", "infinity");
        if (created.exitCode() != 0) {
            throw new IllegalStateException("创建实验容器失败: " + created.output());
        }

        String containerId = created.output().trim();
        CommandResult started = run(Duration.ofSeconds(20), "start", containerId);
        if (started.exitCode() != 0) {
            destroy(containerId);
            throw new IllegalStateException("启动实验容器失败: " + started.output());
        }
        return containerId;
    }

    @Override
    public Process openTerminal(String containerId) throws IOException {
        List<String> command = dockerArgs(
                "exec", "-i",
                "-e", "TERM=xterm-256color",
                "-e", "PS1=student@linux-lab:\\w\\$ ",
                containerId,
                "script", "-qefc", "/bin/bash --noprofile --norc -i", "/dev/null");
        return new ProcessBuilder(command)
                .redirectErrorStream(true)
                .start();
    }

    @Override
    public CommandResult execute(String containerId, List<String> command) {
        List<String> args = new ArrayList<>();
        args.add("exec");
        args.add(containerId);
        args.addAll(command);
        return run(Duration.ofSeconds(8), args.toArray(String[]::new));
    }

    @Override
    public void destroy(String containerId) {
        if (containerId == null || containerId.isBlank()) {
            return;
        }
        CommandResult result = run(Duration.ofSeconds(20), "rm", "-f", containerId);
        if (result.exitCode() != 0 && !result.output().contains("No such container")) {
            log.warn("删除实验容器 {} 失败: {}", containerId, result.output());
        }
    }

    @Override
    public void cleanupManagedContainers() {
        CommandResult listed = run(Duration.ofSeconds(15),
                "ps", "-aq", "--filter", "label=linux-learn.managed=true");
        if (listed.exitCode() != 0 || listed.output().isBlank()) {
            return;
        }
        listed.output().lines()
                .map(String::trim)
                .filter(id -> !id.isBlank())
                .forEach(this::destroy);
    }

    private CommandResult run(Duration timeout, String... args) {
        Process process = null;
        try {
            process = new ProcessBuilder(dockerArgs(args))
                    .redirectErrorStream(true)
                    .start();
            boolean completed = process.waitFor(timeout.toMillis(), TimeUnit.MILLISECONDS);
            if (!completed) {
                process.destroyForcibly();
                return new CommandResult(124, "命令执行超时");
            }
            String output = new String(process.getInputStream().readAllBytes(), StandardCharsets.UTF_8);
            return new CommandResult(process.exitValue(), output.strip());
        } catch (IOException e) {
            return new CommandResult(127, "无法执行 Docker 命令: " + e.getMessage());
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            if (process != null) {
                process.destroyForcibly();
            }
            return new CommandResult(130, "命令被中断");
        }
    }

    private List<String> dockerArgs(String... args) {
        List<String> command = new ArrayList<>();
        command.add(dockerCommand);
        command.addAll(Arrays.asList(args));
        return command;
    }
}
