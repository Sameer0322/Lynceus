package io.github.lynceus.metrics.config;

import io.github.lynceus.security.JwtAuthFilter;
import io.github.lynceus.security.JwtUtil;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;

import static org.springframework.security.config.Customizer.withDefaults;

@Configuration
@EnableWebSecurity
public class SecurityConfig {

    @Value("${app.jwt-secret}")
    private String jwtSecret;

    @Bean
    JwtUtil jwtUtil() { return new JwtUtil(jwtSecret); }

    @Bean
    JwtAuthFilter jwtAuthFilter(JwtUtil jwtUtil) { return new JwtAuthFilter(jwtUtil); }

    @Bean
    public SecurityFilterChain filterChain(HttpSecurity http, JwtAuthFilter jwtAuthFilter) throws Exception {
        http
            .csrf(csrf -> csrf.disable())
            .cors(withDefaults())
            .sessionManagement(sm -> sm.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
            .authorizeHttpRequests(auth -> auth
                .requestMatchers("/api/health").permitAll()
                // summary is public so auth-service circuit breaker can call it without a token
                .requestMatchers(HttpMethod.GET, "/api/metrics/summary").permitAll()
                .requestMatchers(HttpMethod.GET, "/api/releases").authenticated()
                .requestMatchers(HttpMethod.GET, "/api/releases/*/pipelines").authenticated()
                .requestMatchers(HttpMethod.POST, "/api/releases").hasRole("ADMIN")
                .requestMatchers(HttpMethod.DELETE, "/api/releases/**").hasRole("ADMIN")
                .requestMatchers(HttpMethod.POST, "/api/releases/*/pipelines").authenticated()
                .requestMatchers(HttpMethod.PATCH, "/api/releases/*/pipelines/order").authenticated()
                .anyRequest().authenticated()
            )
            .addFilterBefore(jwtAuthFilter, UsernamePasswordAuthenticationFilter.class);
        return http.build();
    }
}
