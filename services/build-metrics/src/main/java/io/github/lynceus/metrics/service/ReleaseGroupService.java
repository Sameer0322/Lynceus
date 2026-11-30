package io.github.lynceus.metrics.service;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Map;

@Service
public class ReleaseGroupService {

    private final JdbcClient jdbc;

    public ReleaseGroupService(JdbcClient jdbc) { this.jdbc = jdbc; }

    public List<Map<String, Object>> getAll() {
        return jdbc.sql("SELECT ID, NAME, NOTE FROM PIPELINE_DB_RELEASEGROUPS ORDER BY ID").query().listOfRows();
    }

    public Map<String, Object> create(String name, String note, String createdBy) {
        if (name == null || name.isBlank()) throw new IllegalArgumentException("name is required");
        jdbc.sql("INSERT INTO PIPELINE_DB_RELEASEGROUPS (NAME, NOTE) VALUES (?, ?)").params(name, note).update();
        long id = jdbc.sql("SELECT MAX(ID) FROM PIPELINE_DB_RELEASEGROUPS").query(Long.class).single();
        return Map.of("id", id, "name", name, "note", note == null ? "" : note);
    }

    public void delete(long id, String callerRole) {
        if (!"ADMIN".equalsIgnoreCase(callerRole)) throw new SecurityException("Admin role required");
        jdbc.sql("DELETE FROM PIPELINE_DB_RELEASEPIPELINES WHERE GROUPID = ?").param(id).update();
        jdbc.sql("DELETE FROM PIPELINE_DB_RELEASEGROUPS WHERE ID = ?").param(id).update();
    }

    public List<Map<String, Object>> getPipelines(long groupId) {
        return jdbc.sql(
            "SELECT ID, GROUPID, RUNID, REPO, BRANCH, RUNNUMBER, MESSAGE, NOTE, ADDEDBY, ADDEDAT, DISPLAYORDER, INUMBER " +
            "FROM PIPELINE_DB_RELEASEPIPELINES WHERE GROUPID = ? ORDER BY DISPLAYORDER")
            .param(groupId).query().listOfRows();
    }

    public Map<String, Object> addPipeline(long groupId, Map<String, Object> body, String addedBy) {
        String runId     = str(body, "runId");
        String repo      = str(body, "repo");
        String branch    = str(body, "branch");
        String runNumber = str(body, "runNumber");
        String message   = str(body, "message");
        String note      = str(body, "note");
        String iNumber   = str(body, "iNumber");

        int maxOrder = jdbc.sql("SELECT COALESCE(MAX(DISPLAYORDER),0) FROM PIPELINE_DB_RELEASEPIPELINES WHERE GROUPID = ?")
                .param(groupId).query(Integer.class).single();

        jdbc.sql("INSERT INTO PIPELINE_DB_RELEASEPIPELINES " +
                 "(GROUPID, RUNID, REPO, BRANCH, RUNNUMBER, MESSAGE, NOTE, ADDEDBY, ADDEDAT, DISPLAYORDER, INUMBER) " +
                 "VALUES (?,?,?,?,?,?,?,?,CURRENT_TIMESTAMP,?,?)")
            .params(groupId, runId, repo, branch, runNumber, message, note, addedBy, maxOrder + 1, iNumber)
            .update();

        long id = jdbc.sql("SELECT MAX(ID) FROM PIPELINE_DB_RELEASEPIPELINES WHERE GROUPID = ?")
                .param(groupId).query(Long.class).single();
        return Map.of("id", id, "groupId", groupId, "runId", runId, "repo", repo);
    }

    public void removePipeline(long groupId, long pipelineId, String callerUsername, String callerRole) {
        Map<String, Object> row = jdbc.sql("SELECT ADDEDBY FROM PIPELINE_DB_RELEASEPIPELINES WHERE ID = ? AND GROUPID = ?")
                .params(pipelineId, groupId).query().singleRow();
        String addedBy = (String) row.get("ADDEDBY");
        if (!"ADMIN".equalsIgnoreCase(callerRole) && !callerUsername.equals(addedBy)) {
            throw new SecurityException("Cannot remove a pipeline added by another user");
        }
        jdbc.sql("DELETE FROM PIPELINE_DB_RELEASEPIPELINES WHERE ID = ? AND GROUPID = ?")
            .params(pipelineId, groupId).update();
    }

    public void reorder(long groupId, List<Map<String, Object>> order) {
        for (Map<String, Object> entry : order) {
            long id = toLong(entry.get("id"));
            int displayOrder = ((Number) entry.get("displayOrder")).intValue();
            jdbc.sql("UPDATE PIPELINE_DB_RELEASEPIPELINES SET DISPLAYORDER = ? WHERE ID = ? AND GROUPID = ?")
                .params(displayOrder, id, groupId).update();
        }
    }

    private String str(Map<String, Object> m, String key) {
        Object v = m.get(key);
        return v == null ? "" : v.toString();
    }

    private long toLong(Object o) {
        if (o instanceof Number n) return n.longValue();
        return Long.parseLong(o.toString());
    }
}
