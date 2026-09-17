package com.linuxlearn.course;

import java.util.List;

public record CourseCatalog(List<CourseDefinition> courses) {
    public record CourseDefinition(
            String id,
            String title,
            String description,
            List<LabDefinition> labs) {
    }

    public record LabDefinition(
            String id,
            String title,
            String description,
            String difficulty,
            Integer estimatedMinutes,
            String image,
            Integer timeoutSeconds,
            List<TaskDefinition> tasks) {
    }

    public record TaskDefinition(
            String id,
            String title,
            String description,
            String hint,
            String answer,
            List<CheckDefinition> checks) {
    }

    public record CheckDefinition(
            String type,
            String label,
            String path,
            String expected,
            List<String> command) {
    }
}

