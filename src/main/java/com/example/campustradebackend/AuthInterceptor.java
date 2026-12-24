package com.example.campustradebackend;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.HandlerInterceptor;

/** 从请求头或参数里解析 token，把真实身份挂到 request 上，供接口做权限判断。 */
@Component
public class AuthInterceptor implements HandlerInterceptor {

    public static final String TOKEN_HEADER = "X-Auth-Token";
    public static final String ATTR_USER = "authUser";

    @Autowired
    private AuthService authService;

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) {
        if ("OPTIONS".equalsIgnoreCase(request.getMethod())) return true;
        String token = request.getHeader(TOKEN_HEADER);
        if (token == null || token.isBlank()) token = request.getParameter("token");
        AuthService.SessionUser user = authService.get(token);
        if (user != null) request.setAttribute(ATTR_USER, user);
        return true;   // 不在这里全局拦截，公开接口仍可匿名访问；受保护接口由 AuthGuard 校验
    }
}
