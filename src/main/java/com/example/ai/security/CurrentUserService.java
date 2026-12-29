package com.example.ai.security;

import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.stereotype.Component;

import java.util.Set;
import java.util.stream.Collectors;

@Component
public class CurrentUserService {

    public UserContext getCurrentUser() {

        var authentication = SecurityContextHolder
                .getContext()
                .getAuthentication();

        if (!(authentication instanceof JwtAuthenticationToken token)
                || !token.isAuthenticated()) {

            throw new AccessDeniedException(
                    "Authenticated JWT required"
            );
        }

        var jwt = token.getToken();

        String tenantId = jwt.getClaimAsString("tenant_id");

        String department = jwt.getClaimAsString("department");

        String userId = jwt.getSubject();

        if (tenantId == null || tenantId.isBlank()
                || department == null || department.isBlank()
                || userId == null || userId.isBlank()) {

            throw new AccessDeniedException(
                    "Required identity claims are missing"
            );
        }

        Set<String> authorities = token.getAuthorities()
                .stream()
                .map(GrantedAuthority::getAuthority)
                .collect(Collectors.toUnmodifiableSet());

        return new UserContext(
                userId,
                tenantId,
                department,
                authorities
        );
    }
}