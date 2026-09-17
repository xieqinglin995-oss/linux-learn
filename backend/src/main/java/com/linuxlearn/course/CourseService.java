package com.linuxlearn.course;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.dataformat.yaml.YAMLFactory;
import com.linuxlearn.course.CourseCatalog.CourseDefinition;
import com.linuxlearn.course.CourseCatalog.LabDefinition;
import jakarta.annotation.PostConstruct;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.util.List;

@Service
public class CourseService {
    private CourseCatalog catalog;

    @PostConstruct
    void loadCatalog() throws IOException {
        ObjectMapper mapper = new ObjectMapper(new YAMLFactory());
        try (var input = new ClassPathResource("content/courses.yml").getInputStream()) {
            this.catalog = mapper.readValue(input, CourseCatalog.class);
        }
    }

    public List<CourseDefinition> findAll() {
        return catalog.courses();
    }

    public LabDefinition getLab(String labId) {
        return catalog.courses().stream()
                .flatMap(course -> course.labs().stream())
                .filter(lab -> lab.id().equals(labId))
                .findFirst()
                .orElseThrow(() -> new IllegalArgumentException("实验不存在: " + labId));
    }
}

