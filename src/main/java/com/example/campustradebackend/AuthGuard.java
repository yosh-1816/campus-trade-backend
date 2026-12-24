package com.example.campustradebackend;

import jakarta.servlet.http.HttpServletRequest;

/** 受保护接口统一从这里取「当前登录用户」，忽略请求里的 userId / role 参数。 */
public final class AuthGuard {

    private AuthGuard() {}

    public static AuthService.SessionUser require(HttpServletRequest request) {
        Object attr = request.getAttribute(AuthInterceptor.ATTR_USER);
        if (!(attr instanceof AuthService.SessionUser user)) {
            throw new AuthException(401, "请先登录");
        }
        return user;
    }

    public static AuthService.SessionUser requireAdmin(HttpServletRequest request) {
        AuthService.SessionUser user = require(request);
        if (!user.isAdmin()) throw new AuthException(403, "只有管理员可以操作");
        return user;
    }

    /** 普通用户只能操作自己的数据，管理员放行。 */
    public static void requireSelfOrAdmin(HttpServletRequest request, Long targetUserId) {
        AuthService.SessionUser user = require(request);
        if (user.isAdmin()) return;
        if (targetUserId == null || !targetUserId.equals(user.getId())) {
            throw new AuthException(403, "无权操作他人的数据");
        }
    }
}
