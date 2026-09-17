package com.linuxlearn.runtime;

import java.io.IOException;
import java.util.List;

public interface LabRuntime {
    String create(String sessionId, String image);

    Process openTerminal(String containerId) throws IOException;

    CommandResult execute(String containerId, List<String> command);

    void destroy(String containerId);

    void cleanupManagedContainers();
}

