package io.github.lynceus.auth.controller;

import io.github.lynceus.auth.client.MetricsClient;
import io.github.lynceus.auth.client.MetricsSummary;
import io.github.lynceus.auth.security.JwtUtil;
import io.github.lynceus.auth.service.AuthService;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/auth")
public class AuthController {

    private final AuthService authService;
    private final JwtUtil jwtUtil;
    private final MetricsClient metricsClient;

    public AuthController(AuthService authService, JwtUtil jwtUtil, MetricsClient metricsClient) {
        this.authService = authService;
        this.jwtUtil = jwtUtil;
        this.metricsClient = metricsClient;
    }

    @PostMapping("/login")
    public ResponseEntity<Map<String, String>> login(@RequestBody Map<String, String> body,
                                                      HttpServletRequest request) {
        String ip = request.getRemoteAddr();
        return ResponseEntity.ok(authService.login(body.get("username"), body.get("password"), ip));
    }

    @PostMapping("/refresh")
    public ResponseEntity<Map<String, String>> refresh(Authentication auth) {
        return ResponseEntity.ok(authService.refresh(auth.getName()));
    }

    @GetMapping("/me")
    public ResponseEntity<Map<String, Object>> me(Authentication auth) {
        return ResponseEntity.ok(authService.me(auth.getName()));
    }

    @GetMapping("/users")
    public ResponseEntity<List<Map<String, Object>>> listUsers() {
        return ResponseEntity.ok(authService.listUsers());
    }

    @PostMapping("/register")
    public ResponseEntity<Void> register(@RequestBody Map<String, String> body) {
        authService.register(body.get("username"), body.get("password"), body.get("role"));
        return ResponseEntity.ok().build();
    }

    @DeleteMapping("/users/{username}")
    public ResponseEntity<Void> deleteUser(@PathVariable String username) {
        authService.deleteUser(username);
        return ResponseEntity.ok().build();
    }

    @PostMapping("/users/{username}/reset-password")
    public ResponseEntity<Void> resetPassword(@PathVariable String username,
                                               @RequestBody Map<String, String> body) {
        authService.adminResetPassword(username, body.get("password"));
        return ResponseEntity.ok().build();
    }

    @PatchMapping("/users/{username}/role")
    public ResponseEntity<Void> changeRole(@PathVariable String username,
                                            @RequestBody Map<String, String> body) {
        authService.changeRole(username, body.get("role"));
        return ResponseEntity.ok().build();
    }

    @PostMapping("/change-password")
    public ResponseEntity<Void> changePassword(@RequestBody Map<String, String> body,
                                                Authentication auth) {
        authService.changePassword(auth.getName(), body.get("currentPassword"), body.get("newPassword"));
        return ResponseEntity.ok().build();
    }
}
