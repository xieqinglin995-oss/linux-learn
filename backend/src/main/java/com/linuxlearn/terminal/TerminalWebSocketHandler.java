package com.linuxlearn.terminal;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.linuxlearn.session.LabSessionService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.socket.CloseStatus;
import org.springframework.web.socket.TextMessage;
import org.springframework.web.socket.WebSocketSession;
import org.springframework.web.socket.handler.ConcurrentWebSocketSessionDecorator;
import org.springframework.web.socket.handler.TextWebSocketHandler;
import org.springframework.web.util.UriComponentsBuilder;

import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

@Component
public class TerminalWebSocketHandler extends TextWebSocketHandler {
    private static final Logger log = LoggerFactory.getLogger(TerminalWebSocketHandler.class);

    private final LabSessionService sessionService;
    private final ObjectMapper objectMapper;
    private final Map<String, TerminalConnection> connections = new ConcurrentHashMap<>();
    private final ExecutorService ioExecutor = Executors.newCachedThreadPool();

    public TerminalWebSocketHandler(LabSessionService sessionService, ObjectMapper objectMapper) {
        this.sessionService = sessionService;
        this.objectMapper = objectMapper;
    }

    @Override
    public void afterConnectionEstablished(WebSocketSession rawSession) throws Exception {
        WebSocketSession session = new ConcurrentWebSocketSessionDecorator(rawSession, 10_000, 1024 * 1024);
        try {
            UUID labSessionId = extractSessionId(session.getUri());
            Process process = sessionService.openTerminal(labSessionId);
            connections.put(session.getId(), new TerminalConnection(process, process.getOutputStream()));
            send(session, "status", "connected");
            send(session, "output", "\u001b[1;32m实验终端已连接\u001b[0m\r\n");
            streamOutput(session, process);
        } catch (Exception exception) {
            send(session, "error", exception.getMessage());
            session.close(CloseStatus.BAD_DATA);
        }
    }

    @Override
    protected void handleTextMessage(WebSocketSession session, TextMessage message) throws Exception {
        TerminalConnection connection = connections.get(session.getId());
        if (connection == null) {
            return;
        }
        JsonNode payload = objectMapper.readTree(message.getPayload());
        if ("input".equals(payload.path("type").asText())) {
            byte[] bytes = payload.path("data").asText().getBytes(StandardCharsets.UTF_8);
            connection.input().write(bytes);
            connection.input().flush();
        }
    }

    @Override
    public void afterConnectionClosed(WebSocketSession session, CloseStatus status) {
        closeConnection(session.getId());
    }

    @Override
    public void handleTransportError(WebSocketSession session, Throwable exception) {
        log.debug("终端连接异常: {}", exception.getMessage());
        closeConnection(session.getId());
    }

    private void streamOutput(WebSocketSession session, Process process) {
        ioExecutor.submit(() -> {
            try (var reader = new InputStreamReader(process.getInputStream(), StandardCharsets.UTF_8)) {
                char[] buffer = new char[2048];
                int count;
                while ((count = reader.read(buffer)) >= 0 && session.isOpen()) {
                    send(session, "output", new String(buffer, 0, count));
                }
                int exitCode = process.waitFor();
                if (session.isOpen()) {
                    send(session, "exit", Integer.toString(exitCode));
                    session.close(CloseStatus.NORMAL);
                }
            } catch (Exception exception) {
                if (session.isOpen()) {
                    try {
                        send(session, "error", "终端连接已中断: " + exception.getMessage());
                        session.close(CloseStatus.SERVER_ERROR);
                    } catch (Exception ignored) {
                        // Connection is already being closed.
                    }
                }
            } finally {
                closeConnection(session.getId());
            }
        });
    }

    private UUID extractSessionId(URI uri) {
        if (uri == null) {
            throw new IllegalArgumentException("缺少实验会话 ID");
        }
        String value = UriComponentsBuilder.fromUri(uri).build()
                .getQueryParams().getFirst("sessionId");
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException("缺少实验会话 ID");
        }
        return UUID.fromString(value);
    }

    private void send(WebSocketSession session, String type, String data) throws Exception {
        String json = objectMapper.writeValueAsString(Map.of("type", type, "data", data == null ? "" : data));
        session.sendMessage(new TextMessage(json));
    }

    private void closeConnection(String socketId) {
        TerminalConnection connection = connections.remove(socketId);
        if (connection != null) {
            try {
                connection.input().close();
            } catch (Exception ignored) {
            }
            connection.process().destroyForcibly();
        }
    }

    private record TerminalConnection(Process process, OutputStream input) {
    }
}

