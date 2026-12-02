package io.github.lynceus.teamconfig.service;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.jdbc.JdbcTest;
import org.springframework.context.annotation.Import;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.*;

@JdbcTest
@Import(TeamsConfigService.class)
class TeamsConfigServiceTest {

    @Autowired
    TeamsConfigService service;

    @Test
    void isEmpty_onEmptyDb_returnsTrue() {
        assertThat(service.isEmpty()).isTrue();
    }

    @Test
    void create_and_getAll() {
        service.create("Backend");
        List<Map<String, Object>> teams = service.getAll();
        assertThat(teams).hasSize(1);
        assertThat(teams.get(0).get("NAME")).isEqualTo("Backend");
        assertThat(teams.get(0).get("repos")).isInstanceOf(List.class);
    }

    @Test
    void create_blankName_throws() {
        assertThatThrownBy(() -> service.create(""))
            .isInstanceOf(IllegalArgumentException.class)
            .hasMessageContaining("required");
    }

    @Test
    void update_success() {
        Map<String, Object> team = service.create("OldName");
        long id = (long) team.get("id");
        service.update(id, "NewName");
        assertThat(service.getAll())
            .anyMatch(t -> "NewName".equals(t.get("NAME")));
    }

    @Test
    void update_notFound_throws() {
        assertThatThrownBy(() -> service.update(9999L, "Name"))
            .isInstanceOf(IllegalArgumentException.class)
            .hasMessageContaining("not found");
    }

    @Test
    void delete_removesTeamAndRepos() {
        Map<String, Object> team = service.create("ToDelete");
        long id = (long) team.get("id");
        service.addRepo(id, "org/repo");
        service.delete(id);
        assertThat(service.isEmpty()).isTrue();
    }

    @Test
    void addRepo_success() {
        Map<String, Object> team = service.create("TeamA");
        long id = (long) team.get("id");
        service.addRepo(id, "myorg/myrepo");
        List<Map<String, Object>> teams = service.getAll();
        @SuppressWarnings("unchecked")
        List<String> repos = (List<String>) teams.get(0).get("repos");
        assertThat(repos).containsExactly("myorg/myrepo");
    }

    @Test
    void addRepo_invalidFormat_throws() {
        Map<String, Object> team = service.create("TeamB");
        long id = (long) team.get("id");
        assertThatThrownBy(() -> service.addRepo(id, "not-valid-format"))
            .isInstanceOf(IllegalArgumentException.class)
            .hasMessageContaining("owner/repo");
    }

    @Test
    void addRepo_slashInSubpath_throws() {
        Map<String, Object> team = service.create("TeamC");
        long id = (long) team.get("id");
        assertThatThrownBy(() -> service.addRepo(id, "org/repo/extra"))
            .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void addRepo_validFormatsAccepted() {
        Map<String, Object> team = service.create("TeamD");
        long id = (long) team.get("id");
        // hyphen, dot, underscore in both segments should all pass
        assertThatCode(() -> service.addRepo(id, "my-org/my.repo_1")).doesNotThrowAnyException();
    }

    @Test
    void addRepo_teamNotFound_throws() {
        assertThatThrownBy(() -> service.addRepo(9999L, "org/repo"))
            .isInstanceOf(IllegalArgumentException.class)
            .hasMessageContaining("not found");
    }

    @Test
    void removeRepo_success() {
        Map<String, Object> team = service.create("TeamE");
        long id = (long) team.get("id");
        service.addRepo(id, "org/to-remove");
        service.removeRepo(id, "org/to-remove");
        @SuppressWarnings("unchecked")
        List<String> repos = (List<String>) service.getAll().get(0).get("repos");
        assertThat(repos).isEmpty();
    }
}
