package io.github.lynceus.metrics.service;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.jdbc.JdbcTest;
import org.springframework.context.annotation.Import;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.*;

@JdbcTest
@Import(ReleaseGroupService.class)
class ReleaseGroupServiceTest {

    @Autowired
    ReleaseGroupService service;

    @Test
    void create_and_getAll() {
        Map<String, Object> created = service.create("v1.0", "first release", "admin");
        assertThat(created.get("name")).isEqualTo("v1.0");
        List<Map<String, Object>> all = service.getAll();
        assertThat(all).anyMatch(g -> "v1.0".equals(g.get("NAME")));
    }

    @Test
    void create_blankName_throws() {
        assertThatThrownBy(() -> service.create("", null, "admin"))
            .isInstanceOf(IllegalArgumentException.class)
            .hasMessageContaining("required");
    }

    @Test
    void delete_nonAdminRole_throws() {
        Map<String, Object> g = service.create("v2.0", null, "admin");
        long id = (long) g.get("id");
        assertThatThrownBy(() -> service.delete(id, "USER"))
            .isInstanceOf(SecurityException.class);
    }

    @Test
    void delete_adminRole_removesGroup() {
        Map<String, Object> g = service.create("v3.0", null, "admin");
        long id = (long) g.get("id");
        service.delete(id, "ADMIN");
        assertThat(service.getAll()).noneMatch(r -> "v3.0".equals(r.get("NAME")));
    }

    @Test
    void addPipeline_and_getPipelines() {
        Map<String, Object> g = service.create("v4.0", null, "admin");
        long groupId = (long) g.get("id");
        Map<String, Object> body = Map.of(
            "runId", "run-1", "repo", "org/repo", "branch", "main",
            "runNumber", "42", "message", "fix", "note", "", "iNumber", ""
        );
        Map<String, Object> pipeline = service.addPipeline(groupId, body, "alice");
        assertThat(service.getPipelines(groupId)).hasSize(1);
        assertThat(pipeline.get("repo")).isEqualTo("org/repo");
    }

    @Test
    void removePipeline_notFound_throws() {
        Map<String, Object> g = service.create("v5.0", null, "admin");
        long groupId = (long) g.get("id");
        assertThatThrownBy(() -> service.removePipeline(groupId, 9999L, "alice", "ADMIN"))
            .isInstanceOf(IllegalArgumentException.class)
            .hasMessageContaining("not found");
    }

    @Test
    void removePipeline_byOwner_succeeds() {
        Map<String, Object> g = service.create("v6.0", null, "admin");
        long groupId = (long) g.get("id");
        Map<String, Object> body = Map.of(
            "runId", "run-2", "repo", "org/repo2", "branch", "main",
            "runNumber", "5", "message", "msg", "note", "", "iNumber", ""
        );
        service.addPipeline(groupId, body, "bob");
        long pipelineId = (long) service.getPipelines(groupId).get(0).get("ID");
        service.removePipeline(groupId, pipelineId, "bob", "USER");
        assertThat(service.getPipelines(groupId)).isEmpty();
    }
}
