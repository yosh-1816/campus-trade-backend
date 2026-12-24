package com.example.campustradebackend;

import org.springframework.stereotype.Component;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 轻量级登录会话：登录成功后后端发放 token，后续请求凭 token 识别真实身份。
 * 权限判断不再信任客户端传来的 role 参数。
 */
@Component
public class AuthService {

    private final Map<String, SessionUser> tokens = new ConcurrentHashMap<>();

    public String login(Long id, String username, String role) {
        String token = UUID.randomUUID().toString().replace("-", "");
        String safeRole = (role == null || role.isBlank()) ? "USER" : role;
        tokens.put(token, new SessionUser(id, username, safeRole));
        return token;
    }

    public SessionUser get(String token) {
        if (token == null || token.isBlank()) return null;
        return tokens.get(token);
    }

    public void logout(String token) {
        if (token != null) tokens.remove(token);
    }

    public static class SessionUser {
        private final Long id;
        private final String username;
        private final String role;

        public SessionUser(Long id, String username, String role) {
            this.id = id;
            this.username = username;
            this.role = role;
        }

        public Long getId() { return id; }
        public String getUsername() { return username; }
        public String getRole() { return role; }
        public boolean isAdmin() { return "ADMIN".equalsIgnoreCase(role); }
    }
}
