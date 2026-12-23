package cn.in12.common.web;

import cn.in12.common.context.LoginUser;
import cn.in12.common.context.LoginUserHolder;
import cn.in12.common.exception.BizException;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class AuthGuardTest {

    @AfterEach
    void clear() {
        LoginUserHolder.clear();
    }

    @Test
    void 未登录时访问受保护资源返回401() {
        BizException ex = assertThrows(BizException.class, AuthGuard::requireLogin);
        assertEquals(401, ex.getCode());
    }

    @Test
    void 普通学生访问管理操作返回403() {
        LoginUserHolder.set(new LoginUser(2L, "student01", "STUDENT"));
        BizException ex = assertThrows(BizException.class, AuthGuard::requireAdmin);
        assertEquals(403, ex.getCode());
    }

    @Test
    void 管理员可通过管理校验() {
        LoginUserHolder.set(new LoginUser(1L, "admin", "ADMIN"));
        LoginUser user = AuthGuard.requireAdmin();
        assertEquals(1L, user.userId());
    }

    @Test
    void 学生不能访问他人数据() {
        LoginUserHolder.set(new LoginUser(2L, "student01", "STUDENT"));
        BizException ex = assertThrows(BizException.class, () -> AuthGuard.requireSelfOrAdmin(99L));
        assertEquals(403, ex.getCode());
    }

    @Test
    void 学生可访问本人数据() {
        LoginUserHolder.set(new LoginUser(2L, "student01", "STUDENT"));
        LoginUser user = AuthGuard.requireSelfOrAdmin(2L);
        assertEquals(2L, user.userId());
    }

    @Test
    void 管理员可访问任意学生数据() {
        LoginUserHolder.set(new LoginUser(1L, "admin", "ADMIN"));
        assertDoesNotThrow(() -> AuthGuard.requireSelfOrAdmin(99L));
    }

    @Test
    void 非学生角色不能走学生提交通道() {
        LoginUserHolder.set(new LoginUser(1L, "admin", "ADMIN"));
        BizException ex = assertThrows(BizException.class, AuthGuard::requireStudent);
        assertEquals(403, ex.getCode());
    }
}
