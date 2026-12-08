package com.pratamamotor.api.config;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.pratamamotor.api.model.ApiResponse;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;

@Configuration
@EnableWebSecurity
@EnableMethodSecurity
public class SecurityConfig {

    private final JwtAuthFilter jwtAuthFilter;
    private final ObjectMapper objectMapper;

    public SecurityConfig(JwtAuthFilter jwtAuthFilter, ObjectMapper objectMapper) {
        this.jwtAuthFilter = jwtAuthFilter;
        this.objectMapper = objectMapper;
    }

    @Bean
    public SecurityFilterChain securityFilterChain(HttpSecurity http) throws Exception {
        http
                .csrf(AbstractHttpConfigurer::disable)
                .cors(Customizer.withDefaults())
                .sessionManagement(sm -> sm.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .exceptionHandling(eh -> eh
                        .authenticationEntryPoint((req, res, ex) -> writeError(res, 401,
                                "Sesi tidak valid atau belum login. Silakan login terlebih dahulu."))
                        .accessDeniedHandler((req, res, ex) -> writeError(res, 403,
                                "Akses ditolak: Peran akun Anda tidak memiliki izin untuk fitur ini."))
                )
                .authorizeHttpRequests(auth -> auth
                        .requestMatchers(HttpMethod.OPTIONS, "/**").permitAll()
                        .requestMatchers("/api/v1/auth/**", "/swagger-ui.html", "/swagger-ui/**", "/v3/api-docs/**").permitAll()
                        .requestMatchers("/api/v1/dashboard/**").hasAnyRole("ADMIN", "SERVICE_ADVISOR", "CASHIER")
                        .requestMatchers(HttpMethod.GET, "/api/v1/attendance/present-today").hasAnyRole("ADMIN", "SERVICE_ADVISOR", "CASHIER")
                        .requestMatchers("/api/v1/attendance/**").hasAnyRole("ADMIN", "SERVICE_ADVISOR")
                        .requestMatchers(HttpMethod.GET, "/api/v1/spk/ready-to-pay", "/api/v1/spk/catalog", "/api/v1/spk/*").hasAnyRole("ADMIN", "SERVICE_ADVISOR", "CASHIER")
                        .requestMatchers("/api/v1/spk/**").hasAnyRole("ADMIN", "SERVICE_ADVISOR")
                        .requestMatchers("/api/v1/pos/**").hasAnyRole("ADMIN", "CASHIER")
                        .requestMatchers("/api/v1/inbound/**").hasAnyRole("ADMIN", "SERVICE_ADVISOR")
                        .requestMatchers(HttpMethod.GET, "/api/v1/hpp-history/**").hasAnyRole("ADMIN", "SERVICE_ADVISOR")
                        .requestMatchers("/api/v1/hpp-history/**").hasRole("ADMIN")
                        .requestMatchers(HttpMethod.GET, "/api/v1/master/**").hasAnyRole("ADMIN", "SERVICE_ADVISOR", "CASHIER")
                        .requestMatchers("/api/v1/master/**").hasRole("ADMIN")
                        .requestMatchers(HttpMethod.GET, "/api/v1/inventory/**").hasAnyRole("ADMIN", "SERVICE_ADVISOR", "CASHIER")
                        .requestMatchers("/api/v1/inventory/users/**").hasRole("ADMIN")
                        .requestMatchers("/api/v1/inventory/**").hasAnyRole("ADMIN", "SERVICE_ADVISOR")
                        .requestMatchers("/api/v1/finance/**").hasRole("ADMIN")
                        .anyRequest().authenticated()
                )
                .addFilterBefore(jwtAuthFilter, UsernamePasswordAuthenticationFilter.class);

        return http.build();
    }

    private void writeError(HttpServletResponse response, int status, String message) throws java.io.IOException {
        response.setStatus(status);
        response.setContentType(MediaType.APPLICATION_JSON_VALUE);
        response.setCharacterEncoding("UTF-8");
        objectMapper.writeValue(response.getWriter(), ApiResponse.fail(message));
    }
}
