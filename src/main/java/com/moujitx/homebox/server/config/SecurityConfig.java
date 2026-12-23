package com.moujitx.homebox.server.config;

import com.moujitx.homebox.server.security.ApiKeyAuthenticationFilter;
import com.moujitx.homebox.server.security.JwtAuthenticationFilter;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpMethod;
import org.springframework.boot.web.servlet.FilterRegistrationBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.config.annotation.authentication.configuration.AuthenticationConfiguration;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;

@Configuration
@EnableWebSecurity
@EnableMethodSecurity
@RequiredArgsConstructor
public class SecurityConfig {

    private final JwtAuthenticationFilter jwtAuthenticationFilter;
    private final ApiKeyAuthenticationFilter apiKeyAuthenticationFilter;

    @Bean
    public SecurityFilterChain securityFilterChain(HttpSecurity http) throws Exception {
        http
                .csrf(csrf -> csrf.disable())
                .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .authorizeHttpRequests(auth -> auth
                        .requestMatchers("/api/auth/login").permitAll()
                        .requestMatchers("/api/auth/oidc/**").permitAll()
                        .requestMatchers("/.well-known/**").permitAll()
                        .requestMatchers("/oauth/register", "/oauth/authorize", "/oauth/token", "/oauth/revoke").permitAll()
                        .requestMatchers("/api/profile/**").authenticated()
                        .requestMatchers("/api/members/**").hasRole("root")
                        .requestMatchers("/api/roles/**").hasRole("root")
                        .requestMatchers("/api/system-config/**").hasRole("root")
                        .requestMatchers("/api/api-keys/**").hasRole("root")
                        .requestMatchers("/api/mcp/audit-logs/**").hasRole("root")
                        .requestMatchers("/api/mcp/oauth/tokens/**").hasRole("root")
                        .requestMatchers("/mcp", "/mcp/**").authenticated()
                        .requestMatchers(HttpMethod.GET, "/api/files", "/api/files/").hasRole("root")
                        .requestMatchers(HttpMethod.POST, "/api/files", "/api/files/").hasRole("root")
                        .requestMatchers("/api/files/*/rename").hasRole("root")
                        .requestMatchers(HttpMethod.DELETE, "/api/files/*").hasRole("root")
                        .anyRequest().authenticated()
                )
                .exceptionHandling(exceptions -> exceptions
                        .authenticationEntryPoint((request, response, authException) -> {
                            response.setStatus(HttpServletResponse.SC_UNAUTHORIZED);
                            if (request.getRequestURI() != null && request.getRequestURI().startsWith("/mcp")) {
                                String baseUrl = com.moujitx.homebox.server.controller.McpOAuthWellKnownController.resolveBaseUrl(request);
                                response.setHeader("WWW-Authenticate",
                                        "Bearer resource_metadata=\"" + baseUrl + "/.well-known/oauth-protected-resource\"");
                            }
                            response.setContentType("application/json");
                            response.getWriter().write("{\"message\":\"Unauthorized\"}");
                        })
                        .accessDeniedHandler((request, response, accessDeniedException) -> {
                            response.setStatus(HttpServletResponse.SC_FORBIDDEN);
                            response.setContentType("application/json");
                            response.getWriter().write("{\"message\":\"Access denied\"}");
                        })
                )
                .addFilterBefore(apiKeyAuthenticationFilter, UsernamePasswordAuthenticationFilter.class)
                .addFilterBefore(jwtAuthenticationFilter, UsernamePasswordAuthenticationFilter.class);

        return http.build();
    }

    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }

    @Bean
    public AuthenticationManager authenticationManager(AuthenticationConfiguration config) throws Exception {
        return config.getAuthenticationManager();
    }

    @Bean
    public FilterRegistrationBean<JwtAuthenticationFilter> jwtFilterRegistration(JwtAuthenticationFilter filter) {
        FilterRegistrationBean<JwtAuthenticationFilter> registration = new FilterRegistrationBean<>(filter);
        registration.setEnabled(false);
        return registration;
    }

    @Bean
    public FilterRegistrationBean<ApiKeyAuthenticationFilter> apiKeyFilterRegistration(ApiKeyAuthenticationFilter filter) {
        FilterRegistrationBean<ApiKeyAuthenticationFilter> registration = new FilterRegistrationBean<>(filter);
        registration.setEnabled(false);
        return registration;
    }
}
