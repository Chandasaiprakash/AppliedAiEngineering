package com.example.ai.security;

import lombok.RequiredArgsConstructor;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.util.function.Supplier;

@Component
@RequiredArgsConstructor
public class TenantDatabaseExecutor {

    private final JdbcTemplate jdbcTemplate;

    @Transactional(readOnly = true)
    public <T> T execute(
            UserContext user,
            Supplier<T> operation) {

        bind(user);
        return operation.get();
    }

    @Transactional
    public void write(UserContext user, Runnable operation) {
        bind(user);
        operation.run();
    }

    private void bind(UserContext user) {
        if (user == null
                || user.tenantId() == null
                || user.tenantId().isBlank()
                || user.department() == null
                || user.department().isBlank()) {

            throw new IllegalArgumentException(
                    "Tenant and department are required"
            );
        }

        jdbcTemplate.queryForObject(
                "SELECT set_config('app.tenant_id', ?, true)",
                String.class,
                user.tenantId()
        );

        jdbcTemplate.queryForObject(
                "SELECT set_config('app.department', ?, true)",
                String.class,
                user.department()
        );
    }
}