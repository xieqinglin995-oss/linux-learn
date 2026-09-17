package com.linuxlearn;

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

        assertThat(service.findAll()).hasSize(1);
        assertThat(service.findAll().get(0).labs()).hasSize(15);
        assertThat(service.getLab("directory-permission").title()).isEqualTo("目录与权限");
        assertThat(service.getLab("tar-archive").title()).isEqualTo("tar 打包归档");
    }
}

