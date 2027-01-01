package com.example.ai.agent.security;

import com.example.ai.security.UserContext;
import org.springframework.ai.chat.model.ToolContext;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

@Component
public class ToolAuthorizationService {
    public static final String USER_CONTEXT = "userContext";

    public UserContext requireUser(ToolContext context, String authority) {
        if (context == null || !(context.getContext().get(USER_CONTEXT) instanceof UserContext user)
                || !StringUtils.hasText(user.tenantId()) || !StringUtils.hasText(user.department())
                || !StringUtils.hasText(user.userId()) || !user.authorities().contains(authority)) {
            throw new AccessDeniedException("Tool access denied");
        }
        return user;
    }
}
