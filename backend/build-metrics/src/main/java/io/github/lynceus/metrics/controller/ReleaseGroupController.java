package io.github.lynceus.metrics.controller;

import io.github.lynceus.metrics.service.ReleaseGroupService;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/releases")
public class ReleaseGroupController {

    private final ReleaseGroupService service;

    public ReleaseGroupController(ReleaseGroupService service) { this.service = service; }

    @GetMapping
    public List<Map<String, Object>> getAll() { 
        return service.getAll(); 
    }

    @PostMapping
    public ResponseEntity<Map<String, Object>> create(@RequestBody Map<String, Object> body, Authentication auth) {
        return ResponseEntity.ok(service.create(
            str(body, "name"), str(body, "note"), auth.getName()));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(@PathVariable long id, Authentication auth) {
        String role = auth.getAuthorities().stream()
            .map(a -> a.getAuthority().replace("ROLE_", ""))
            .findFirst().orElse("");
        service.delete(id, role);
        return ResponseEntity.ok().build();
    }

    @GetMapping("/{id}/pipelines")
    public List<Map<String, Object>> getPipelines(@PathVariable long id) {
        return service.getPipelines(id);
    }

    @PostMapping("/{id}/pipelines")
    public ResponseEntity<Map<String, Object>> addPipeline(
            @PathVariable long id, @RequestBody Map<String, Object> body, Authentication auth) {
        return ResponseEntity.ok(service.addPipeline(id, body, auth.getName()));
    }

    @DeleteMapping("/{id}/pipelines/{pipelineId}")
    public ResponseEntity<Void> removePipeline(
            @PathVariable long id, @PathVariable long pipelineId, Authentication auth) {
        String role = auth.getAuthorities().stream()
            .map(a -> a.getAuthority().replace("ROLE_", ""))
            .findFirst().orElse("");
        service.removePipeline(id, pipelineId, auth.getName(), role);
        return ResponseEntity.ok().build();
    }

    @PatchMapping("/{id}/pipelines/order")
    public ResponseEntity<Void> reorder(
            @PathVariable long id, @RequestBody List<Map<String, Object>> order) {
        service.reorder(id, order);
        return ResponseEntity.ok().build();
    }

    private String str(Map<String, Object> m, String key) {
        Object v = m.get(key);
        return v == null ? "" : v.toString();
    }
}
