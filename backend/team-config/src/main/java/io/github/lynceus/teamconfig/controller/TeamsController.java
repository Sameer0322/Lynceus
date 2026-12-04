package io.github.lynceus.teamconfig.controller;

import io.github.lynceus.teamconfig.service.TeamsConfigService;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/teams")
public class TeamsController {

    private final TeamsConfigService service;

    public TeamsController(TeamsConfigService service) { this.service = service; }

    @GetMapping
    public List<Map<String, Object>> getAll() { 
        return service.getAll(); 
    }

    @PostMapping
    public ResponseEntity<Map<String, Object>> create(@RequestBody Map<String, String> body) {
        return ResponseEntity.ok(service.create(body.get("name")));
    }

    @PutMapping("/{id}")
    public ResponseEntity<Void> update(@PathVariable long id, @RequestBody Map<String, String> body) {
        service.update(id, body.get("name"));
        return ResponseEntity.ok().build();
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(@PathVariable long id) {
        service.delete(id);
        return ResponseEntity.ok().build();
    }

    @PostMapping("/{id}/repos")
    public ResponseEntity<Void> addRepo(@PathVariable long id, @RequestBody Map<String, String> body) {
        service.addRepo(id, body.get("repo"));
        return ResponseEntity.ok().build();
    }

    @DeleteMapping("/{id}/repos")
    public ResponseEntity<Void> removeRepo(@PathVariable long id, @RequestBody Map<String, String> body) {
        service.removeRepo(id, body.get("repo"));
        return ResponseEntity.ok().build();
    }
}
