package com.linuxlearn;

import com.linuxlearn.course.CourseCatalog.CourseDefinition;
import com.linuxlearn.course.CourseService;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class CourseServiceTest {
    @Test
    void loadsCourseCatalog() throws Exception {
        CourseService service = new CourseService();
        var method = CourseService.class.getDeclaredMethod("loadCatalog");
        method.setAccessible(true);
        method.invoke(service);

        assertThat(service.findAll()).hasSize(7);
        assertThat(service.findAll().get(0).id()).isEqualTo("linux-ops");
        assertThat(service.findAll().get(0).labs()).hasSize(20);
        assertThat(service.getLab("directory-permission").title()).isEqualTo("目录与权限");
        assertThat(service.getLab("tar-archive").title()).isEqualTo("tar 打包归档");
    }

    @Test
    void exposesEveryTechnologyTrack() throws Exception {
        CourseService service = new CourseService();
        var method = CourseService.class.getDeclaredMethod("loadCatalog");
        method.setAccessible(true);
        method.invoke(service);

        assertThat(service.findAll()).extracting(CourseDefinition::id)
                .containsExactly("linux-ops", "docker-ops", "k8s-ops", "shell-scripting",
                        "incident-response", "database-ops", "dns-ops");

        // Linux 保留 20 题，其余技术线各 10 题。
        service.findAll().forEach(course -> assertThat(course.labs())
                .hasSize("linux-ops".equals(course.id()) ? 20 : 10));

        // 新增技术线的实验都能被检索到，且都使用基础镜像。
        assertThat(service.getLab("dockerfile-basic").title()).isEqualTo("编写基础 Dockerfile");
        assertThat(service.getLab("csv-join").title()).isEqualTo("命令行关联查询");
        assertThat(service.getLab("dns-report").title()).isEqualTo("汇总解析记录");
        assertThat(service.findAll())
                .flatExtracting(CourseDefinition::labs)
                .allSatisfy(lab -> assertThat(lab.image()).isEqualTo("linux-learn/lab-basic:v1"));
    }

    @Test
    void everyTaskCarriesHintAndAnswer() throws Exception {
        CourseService service = new CourseService();
        var method = CourseService.class.getDeclaredMethod("loadCatalog");
        method.setAccessible(true);
        method.invoke(service);

        var tasks = service.findAll().stream()
                .flatMap(course -> course.labs().stream())
                .flatMap(lab -> lab.tasks().stream())
                .toList();

        assertThat(tasks).hasSize(80);
        tasks.forEach(task -> {
            assertThat(task.hint()).as("hint of %s", task.id()).isNotBlank();
            assertThat(task.answer()).as("answer of %s", task.id()).isNotBlank();
        });
    }
}
