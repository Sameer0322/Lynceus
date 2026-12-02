package io.github.lynceus.auth.service;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Transactional;

import java.util.Map;

import static org.assertj.core.api.Assertions.*;

@SpringBootTest
@Transactional
class AuthServiceTest {

    @Autowired
    AuthService service;

    @Test
    void register_newUser_succeeds() {
        service.register("testuser1", "password1", "USER");
        assertThat(service.listUsers())
            .anyMatch(u -> "testuser1".equalsIgnoreCase((String) u.get("USERNAME")));
    }

    @Test
    void register_duplicateUsername_throws() {
        service.register("dupuser", "password1", "USER");
        assertThatThrownBy(() -> service.register("dupuser", "password2", "USER"))
            .isInstanceOf(IllegalArgumentException.class)
            .hasMessageContaining("already taken");
    }

    @Test
    void register_blankUsername_throws() {
        assertThatThrownBy(() -> service.register("", "password1", "USER"))
            .isInstanceOf(IllegalArgumentException.class)
            .hasMessageContaining("required");
    }

    @Test
    void register_shortPassword_throws() {
        assertThatThrownBy(() -> service.register("shortpwuser", "abc", "USER"))
            .isInstanceOf(IllegalArgumentException.class)
            .hasMessageContaining("8 chars");
    }

    @Test
    void login_withAdminUser_success() {
        // AdminBootstrap creates admin/admin1234 outside the test transaction
        Map<String, String> result = service.login("admin", "admin1234", "127.0.0.1");
        assertThat(result).containsKey("token");
        assertThat(result.get("role")).isEqualTo("ADMIN");
    }

    @Test
    void login_wrongPassword_throws() {
        assertThatThrownBy(() -> service.login("admin", "wrongpassword", "127.0.0.1"))
            .isInstanceOf(IllegalArgumentException.class)
            .hasMessageContaining("Invalid credentials");
    }

    @Test
    void changePassword_success() {
        service.register("cpuser", "oldpass1", "USER");
        service.changePassword("cpuser", "oldpass1", "newpass1");
        Map<String, String> result = service.login("cpuser", "newpass1", "127.0.0.2");
        assertThat(result).containsKey("token");
    }

    @Test
    void changePassword_wrongCurrentPassword_throws() {
        service.register("cpuser2", "mypassword", "USER");
        assertThatThrownBy(() -> service.changePassword("cpuser2", "wrongold", "newpass1"))
            .isInstanceOf(IllegalArgumentException.class)
            .hasMessageContaining("incorrect");
    }

    @Test
    void deleteUser_removesUser() {
        service.register("todelete", "password1", "USER");
        service.deleteUser("todelete");
        assertThat(service.listUsers())
            .noneMatch(u -> "todelete".equalsIgnoreCase((String) u.get("USERNAME")));
    }

    @Test
    void changeRole_updatesRole() {
        service.register("roleuser", "password1", "USER");
        service.changeRole("roleuser", "ADMIN");
        Map<String, Object> me = service.me("roleuser");
        assertThat(me.get("ROLE")).isEqualTo("ADMIN");
    }
}
