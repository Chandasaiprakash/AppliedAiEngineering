package com.example.ai.config;

import jakarta.servlet.DispatcherType;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.web.SecurityFilterChain;

@Configuration
@EnableMethodSecurity
public class SecurityConfig {

    @Bean
    SecurityFilterChain securityFilterChain(
            HttpSecurity http) throws Exception {

        return http

                // Stateless APIs using Authorization bearer headers only.
                .csrf(csrf -> csrf.disable())

                .sessionManagement(session -> session
                        .sessionCreationPolicy(
                                SessionCreationPolicy.STATELESS
                        )
                )

                .authorizeHttpRequests(auth -> auth

                        .dispatcherTypeMatchers(DispatcherType.ERROR)
                        .permitAll()
                        .requestMatchers(HttpMethod.GET, "/api/v1/knowledge/documents/jobs/*")
                        .hasAuthority("SCOPE_rag.read")

                        .requestMatchers("/actuator/health")
                        .permitAll()

                        .requestMatchers(
                                HttpMethod.POST,
                                "/api/rag/ask",
                                "/api/v1/knowledge/search",
                                "/api/v1/knowledge/hybrid-search",
                                "/api/v1/knowledge/advanced-search",
                                "/api/v1/knowledge/hybridask",
                                "/api/v1/knowledge/ask"
                        )
                        .hasAuthority("SCOPE_rag.read")

                        .requestMatchers(
                                HttpMethod.POST,
                                "/api/v1/knowledge/documents"
                        )
                        .hasAuthority("SCOPE_rag.write")

                        .requestMatchers(HttpMethod.POST, "/api/v1/ai/chat", "/api/v1/ai/stream",
                                "/api/v1/tickets/analyze", "/api/v1/embeddings/similarity",
                                "/api/v1/agents/banking/ask")
                        .hasAuthority("SCOPE_ai.use")

                        .requestMatchers(HttpMethod.POST, "/api/v1/agents/ask")
                        .hasAuthority("SCOPE_ai.use")

                        .requestMatchers("/api/rag/evaluate")
                        .hasAuthority("SCOPE_rag.evaluate")

                        .anyRequest()
                        .denyAll()
                )

                .oauth2ResourceServer(oauth -> oauth
                        .jwt(Customizer.withDefaults())
                )

                .build();
    }
}