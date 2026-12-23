package cn.in12.common.context;

/**
 * 当前登录用户上下文（由网关验签后透传，业务服务从请求头解析）。
 */
public record LoginUser(Long userId, String username, String role) {

    public boolean isAdmin() {
        return "ADMIN".equals(role);
    }

    public boolean isStudent() {
        return "STUDENT".equals(role);
    }

    public boolean isInstructor() {
        return "INSTRUCTOR".equals(role);
    }
}
