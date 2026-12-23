package cn.in12.common.web;

import cn.in12.common.context.LoginUser;
import cn.in12.common.context.LoginUserHolder;
import cn.in12.common.exception.BizException;

/**
 * 业务服务内的权限校验工具：所有涉及身份与角色的判断都在服务端完成。
 */
public final class AuthGuard {

    private AuthGuard() {
    }

    public static LoginUser requireLogin() {
        LoginUser user = LoginUserHolder.get();
        if (user == null || user.userId() == null) {
            throw new BizException(401, "未登录或登录状态失效");
        }
        return user;
    }

    public static LoginUser requireAdmin() {
        LoginUser user = requireLogin();
        if (!user.isAdmin()) {
            throw BizException.forbidden("无权限执行该操作");
        }
        return user;
    }

    public static LoginUser requireStudent() {
        LoginUser user = requireLogin();
        if (!user.isStudent()) {
            throw BizException.forbidden("仅学生可执行该操作");
        }
        return user;
    }

    /**
     * 要求当前用户为资源所有者或管理员。
     */
    public static LoginUser requireSelfOrAdmin(Long ownerId) {
        LoginUser user = requireLogin();
        if (!user.isAdmin() && !user.userId().equals(ownerId)) {
            throw BizException.forbidden("无权访问他人数据");
        }
        return user;
    }
}
