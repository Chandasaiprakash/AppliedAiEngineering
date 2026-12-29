package com.example.ai.security;

import java.util.Set;

public record UserContext(

        String userId,

        String tenantId,

        String department,

        Set<String> authorities

) {
    public UserContext {
        authorities = Set.copyOf(authorities);
    }
}