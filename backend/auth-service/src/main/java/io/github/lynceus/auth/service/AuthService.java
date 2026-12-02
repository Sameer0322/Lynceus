package io.github.lynceus.auth.service;

import io.github.lynceus.auth.security.JwtUtil;
import io.github.lynceus.auth.security.LoginRateLimiter;
import org.springframework.jdbc.core.ColumnMapRowMapper;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;

@Service
public class AuthService {

    private final JdbcClient jdbc;
    private final JwtUtil jwtUtil;
    private final LoginRateLimiter rateLimiter;
    private final BCryptPasswordEncoder bcrypt = new BCryptPasswordEncoder();

    public AuthService(JdbcClient jdbc, JwtUtil jwtUtil, LoginRateLimiter rateLimiter) {
        this.jdbc = jdbc;
        this.jwtUtil = jwtUtil;
        this.rateLimiter = rateLimiter;
    }

    public Map<String, String> login(String username, String password, String ip) {
        if (rateLimiter.isBlocked(ip)) throw new SecurityException("Too many failed attempts. Try again later.");
        Optional<Map<String, Object>> userOpt = jdbc.sql(
            "SELECT USERNAME, ROLE, PASSWORDHASH FROM PIPELINE_DB_APPUSERS WHERE USERNAME = ?")
            .param(username).query(new ColumnMapRowMapper()).optional();
        if (userOpt.isEmpty() || !bcrypt.matches(password, (String) userOpt.get().get("PASSWORDHASH"))) {
            rateLimiter.recordFailure(ip);
            throw new IllegalArgumentException("Invalid credentials");
        }
        Map<String, Object> user = userOpt.get();
        rateLimiter.recordSuccess(ip);
        jdbc.sql("UPDATE PIPELINE_DB_APPUSERS SET LASTLOGIN = ? WHERE USERNAME = ?")
            .params(Instant.now().toString(), username).update();
        auditLog(username, "LOGIN");
        String role = (String) user.get("ROLE");
        return Map.of("token", jwtUtil.generate(username, role), "role", role);
    }

    public Map<String, String> refresh(String username) {
        Map<String, Object> user = jdbc.sql(
            "SELECT ROLE FROM PIPELINE_DB_APPUSERS WHERE USERNAME = ?")
            .param(username).query(new ColumnMapRowMapper()).optional()
            .orElseThrow(() -> new SecurityException("User not found"));
        String role = (String) user.get("ROLE");
        return Map.of("token", jwtUtil.generate(username, role));
    }

    public Map<String, Object> me(String username) {
        return jdbc.sql("SELECT USERNAME, ROLE, CREATEDAT, LASTLOGIN FROM PIPELINE_DB_APPUSERS WHERE USERNAME = ?")
            .param(username).query(new ColumnMapRowMapper()).optional()
            .orElseThrow(() -> new SecurityException("User not found"));
    }

    public List<Map<String, Object>> listUsers() {
        return jdbc.sql("SELECT USERNAME, ROLE, CREATEDAT, LASTLOGIN FROM PIPELINE_DB_APPUSERS ORDER BY USERNAME")
            .query().listOfRows();
    }

    public void register(String username, String password, String role) {
        if (username == null || username.isBlank()) throw new IllegalArgumentException("username is required");
        if (password == null || password.length() < 8) throw new IllegalArgumentException("password must be >= 8 chars");
        boolean exists = jdbc.sql("SELECT COUNT(*) FROM PIPELINE_DB_APPUSERS WHERE USERNAME = ?")
            .param(username).query(Integer.class).single() > 0;
        if (exists) throw new IllegalArgumentException("Username already taken");
        String r = (role == null || role.isBlank()) ? "USER" : role.toUpperCase();
        jdbc.sql("INSERT INTO PIPELINE_DB_APPUSERS (USERNAME, ROLE, PASSWORDHASH, CREATEDAT) VALUES (?,?,?,?)")
            .params(username, r, bcrypt.encode(password), Instant.now().toString()).update();
    }

    public void deleteUser(String username) {
        jdbc.sql("DELETE FROM PIPELINE_DB_APPUSERS WHERE USERNAME = ?").param(username).update();
    }

    public void adminResetPassword(String username, String newPassword) {
        if (newPassword == null || newPassword.length() < 8) throw new IllegalArgumentException("password must be >= 8 chars");
        jdbc.sql("UPDATE PIPELINE_DB_APPUSERS SET PASSWORDHASH = ? WHERE USERNAME = ?")
            .params(bcrypt.encode(newPassword), username).update();
        auditLog(username, "ADMIN_RESET_PASSWORD");
    }

    public void changePassword(String username, String oldPassword, String newPassword) {
        Map<String, Object> user = jdbc.sql("SELECT PASSWORDHASH FROM PIPELINE_DB_APPUSERS WHERE USERNAME = ?")
            .param(username).query(new ColumnMapRowMapper()).optional()
            .orElseThrow(() -> new SecurityException("User not found"));
        if (!bcrypt.matches(oldPassword, (String) user.get("PASSWORDHASH"))) {
            throw new IllegalArgumentException("Current password is incorrect");
        }
        if (newPassword == null || newPassword.length() < 8) throw new IllegalArgumentException("password must be >= 8 chars");
        jdbc.sql("UPDATE PIPELINE_DB_APPUSERS SET PASSWORDHASH = ? WHERE USERNAME = ?")
            .params(bcrypt.encode(newPassword), username).update();
        auditLog(username, "CHANGE_PASSWORD");
    }

    public void changeRole(String username, String newRole) {
        if (newRole == null || newRole.isBlank()) throw new IllegalArgumentException("role is required");
        jdbc.sql("UPDATE PIPELINE_DB_APPUSERS SET ROLE = ? WHERE USERNAME = ?")
            .params(newRole.toUpperCase(), username).update();
        auditLog(username, "ROLE_CHANGE:" + newRole.toUpperCase());
    }

    public long userCount() {
        return jdbc.sql("SELECT COUNT(*) FROM PIPELINE_DB_APPUSERS").query(Long.class).single();
    }

    private void auditLog(String username, String action) {
        try {
            jdbc.sql("INSERT INTO PIPELINE_DB_AUDITLOG (USERNAME, ACTION, TIMESTAMP) VALUES (?,?,?)")
                .params(username, action, Instant.now().toString()).update();
        } catch (Exception ignored) {}
    }
}
