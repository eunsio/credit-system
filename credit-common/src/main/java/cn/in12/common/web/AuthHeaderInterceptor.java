package cn.in12.common.web;

import cn.in12.common.context.LoginUser;
import cn.in12.common.context.LoginUserHolder;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.lang.Nullable;
import org.springframework.web.servlet.HandlerInterceptor;

/**
 * 解析网关透传的登录用户请求头（X-User-Id / X-Username / X-Role），写入线程上下文。
 */
public class AuthHeaderInterceptor implements HandlerInterceptor {

    public static final String HEADER_USER_ID = "X-User-Id";
    public static final String HEADER_USERNAME = "X-Username";
    public static final String HEADER_ROLE = "X-Role";

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) {
        String userId = request.getHeader(HEADER_USER_ID);
        String username = request.getHeader(HEADER_USERNAME);
        String role = request.getHeader(HEADER_ROLE);
        if (userId != null && !userId.isBlank()) {
            try {
                LoginUserHolder.set(new LoginUser(Long.parseLong(userId.trim()), username, role));
            } catch (NumberFormatException ignored) {
                LoginUserHolder.clear();
            }
        } else {
            LoginUserHolder.clear();
        }
        return true;
    }

    @Override
    public void afterCompletion(HttpServletRequest request, HttpServletResponse response, Object handler, @Nullable Exception ex) {
        LoginUserHolder.clear();
    }
}
