package io.github.lynceus.auth.config;

import io.github.lynceus.auth.service.AuthService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class AdminBootstrap {

    private static final Logger log = LoggerFactory.getLogger(AdminBootstrap.class);

    @Bean
    public ApplicationRunner bootstrapAdmin(AuthService authService,
                                            @Value("${app.admin.username:admin}") String username,
                                            @Value("${app.admin.password:admin123}") String password) {
        return args -> {
            if (authService.userCount() == 0) {
                authService.register(username, password, "ADMIN");
                log.info("Bootstrap: created admin user '{}'", username);
            }
        };
    }
}
