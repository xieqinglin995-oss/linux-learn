package com.linuxlearn.session;

import com.linuxlearn.session.SessionDtos.LabCheckResponse;
import com.linuxlearn.session.SessionDtos.SessionResponse;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

@RestController
@RequestMapping("/api")
public class LabSessionController {
    private final LabSessionService service;

    public LabSessionController(LabSessionService service) {
        this.service = service;
    }

    @PostMapping("/labs/{labId}/sessions")
    public SessionResponse start(@PathVariable String labId) {
        return service.start(labId);
    }

    @GetMapping("/sessions/{id}")
    public SessionResponse get(@PathVariable UUID id) {
        return service.get(id);
    }

    @PostMapping("/sessions/{id}/check")
    public LabCheckResponse check(@PathVariable UUID id) {
        return service.check(id);
    }

    @PostMapping("/sessions/{id}/reset")
    public SessionResponse reset(@PathVariable UUID id) {
        return service.reset(id);
    }

    @DeleteMapping("/sessions/{id}")
    public ResponseEntity<Void> terminate(@PathVariable UUID id) {
        service.terminate(id);
        return ResponseEntity.noContent().build();
    }
}

