package io.github.lynceus.teamconfig.service;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.jdbc.support.KeyHolder;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Map;

@Service
public class TeamsConfigService {

    private final JdbcClient jdbc;

    public TeamsConfigService(JdbcClient jdbc) { this.jdbc = jdbc; }

    public List<Map<String, Object>> getAll() {
        List<Map<String, Object>> teams = jdbc.sql("SELECT ID, NAME FROM PIPELINE_DB_TEAMS").query().listOfRows();
        teams.forEach(t -> {
            long id = toLong(t.get("ID"));
            List<String> repos = jdbc.sql("SELECT REPO FROM PIPELINE_DB_TEAMREPOS WHERE TEAMID = ?")
                    .param(id).query(String.class).list();
            t.put("repos", repos);
        });
        return teams;
    }

    public Map<String, Object> create(String name) {
        if (name == null || name.isBlank()) throw new IllegalArgumentException("name is required");
        KeyHolder keyHolder = new GeneratedKeyHolder();
        jdbc.sql("INSERT INTO PIPELINE_DB_TEAMS (NAME) VALUES (?)")
            .param(name)
            .update(keyHolder);
        long id = keyHolder.getKey().longValue();
        return Map.of("id", id, "name", name, "repos", List.of());
    }

    public void update(long id, String name) {
        if (name == null || name.isBlank()) throw new IllegalArgumentException("name is required");
        int rows = jdbc.sql("UPDATE PIPELINE_DB_TEAMS SET NAME = ? WHERE ID = ?").params(name, id).update();
        if (rows == 0) throw new IllegalArgumentException("Team not found: " + id);
    }

    public void delete(long id) {
        jdbc.sql("DELETE FROM PIPELINE_DB_TEAMREPOS WHERE TEAMID = ?").param(id).update();
        jdbc.sql("DELETE FROM PIPELINE_DB_TEAMS WHERE ID = ?").param(id).update();
    }

    public void addRepo(long teamId, String repo) {
        if (repo == null || repo.isBlank()) throw new IllegalArgumentException("repo is required");
        if (!repo.matches("^[a-zA-Z0-9_.-]+/[a-zA-Z0-9_.-]+$"))
            throw new IllegalArgumentException("repo must be in owner/repo format (e.g. octocat/hello-world)");
        boolean exists = jdbc.sql("SELECT COUNT(*) FROM PIPELINE_DB_TEAMS WHERE ID = ?")
                .param(teamId).query(Integer.class).single() > 0;
        if (!exists) throw new IllegalArgumentException("Team not found: " + teamId);
        jdbc.sql("INSERT INTO PIPELINE_DB_TEAMREPOS (TEAMID, REPO) VALUES (?, ?)").params(teamId, repo).update();
    }

    public void removeRepo(long teamId, String repo) {
        jdbc.sql("DELETE FROM PIPELINE_DB_TEAMREPOS WHERE TEAMID = ? AND REPO = ?").params(teamId, repo).update();
    }

    public boolean isEmpty() {
        return jdbc.sql("SELECT COUNT(*) FROM PIPELINE_DB_TEAMS").query(Integer.class).single() == 0;
    }

    private long toLong(Object o) {
        if (o instanceof Number n) return n.longValue();
        return Long.parseLong(o.toString());
    }
}
