package cn.in12.auth.service;

import cn.in12.auth.mapper.AuthMapper;
import cn.in12.common.config.JwtProperties;
import cn.in12.common.config.JwtTokenProvider;
import cn.in12.common.entity.User;
import cn.in12.common.exception.BizException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class AuthServiceTest {

    private static final String SECRET = "0123456789abcdef0123456789abcdef";

    @Mock
    private AuthMapper authMapper;
    @Mock
    private PasswordEncoder passwordEncoder;

    private JwtTokenProvider jwtTokenProvider;
    private AuthService authService;

    @BeforeEach
    void setUp() {
        JwtProperties props = new JwtProperties();
        props.setSecret(SECRET);
        props.setExpirationSeconds(3600);
        props.setIssuer("credit-system");
        props.setAudience("credit-web");
        jwtTokenProvider = new JwtTokenProvider(props);
        authService = new AuthService(authMapper, passwordEncoder, jwtTokenProvider);
    }

    private User user(long id, String username, String role, int status) {
        User u = new User();
        u.setId(id);
        u.setUsername(username);
        u.setPassword("$2a$10$hash");
        u.setNickname("昵称");
        u.setRole(role);
        u.setStatus(status);
        return u;
    }

    @Test
    void 登录成功返回令牌与用户信息() {
        when(authMapper.selectOne(any())).thenReturn(user(1L, "admin", "ADMIN", 1));
        when(passwordEncoder.matches("123456", "$2a$10$hash")).thenReturn(true);

        Map<String, Object> data = authService.login("admin", "123456");

        assertNotNull(data.get("token"));
        assertEquals(1L, data.get("userId"));
        assertEquals("ADMIN", data.get("role"));
        assertEquals("admin", data.get("username"));
    }

    @Test
    void 密码错误返回401且不泄露账号是否存在() {
        when(authMapper.selectOne(any())).thenReturn(user(1L, "admin", "ADMIN", 1));
        when(passwordEncoder.matches(any(), any())).thenReturn(false);

        BizException ex = assertThrows(BizException.class, () -> authService.login("admin", "wrong"));
        assertEquals(401, ex.getCode());
        assertEquals("用户名或密码错误", ex.getMessage());
    }

    @Test
    void 账号不存在同样返回401() {
        when(authMapper.selectOne(any())).thenReturn(null);
        BizException ex = assertThrows(BizException.class, () -> authService.login("nobody", "123456"));
        assertEquals(401, ex.getCode());
    }

    @Test
    void 禁用账号登录返回403() {
        when(authMapper.selectOne(any())).thenReturn(user(2L, "student01", "STUDENT", 0));
        when(passwordEncoder.matches(any(), any())).thenReturn(true);

        BizException ex = assertThrows(BizException.class, () -> authService.login("student01", "123456"));
        assertEquals(403, ex.getCode());
    }

    @Test
    void 连续失败五次后锁定并返回429() {
        when(authMapper.selectOne(any())).thenReturn(user(1L, "admin", "ADMIN", 1));
        when(passwordEncoder.matches(any(), any())).thenReturn(false);

        for (int i = 0; i < 5; i++) {
            assertThrows(BizException.class, () -> authService.login("admin", "wrong"));
        }
        BizException locked = assertThrows(BizException.class, () -> authService.login("admin", "123456"));
        assertEquals(429, locked.getCode());
    }

    @Test
    void 当前用户查询返回脱敏信息() {
        when(authMapper.selectById(2L)).thenReturn(user(2L, "student01", "STUDENT", 1));

        User me = authService.currentUser(2L);

        assertEquals("student01", me.getUsername());
        assertNull(me.getPassword(), "返回值必须隐藏密码哈希");
    }

    @Test
    void 当前用户不存在返回401() {
        when(authMapper.selectById(99L)).thenReturn(null);
        BizException ex = assertThrows(BizException.class, () -> authService.currentUser(99L));
        assertEquals(401, ex.getCode());
    }

    @Test
    void 当前用户被禁用返回403() {
        when(authMapper.selectById(2L)).thenReturn(user(2L, "student01", "STUDENT", 0));
        BizException ex = assertThrows(BizException.class, () -> authService.currentUser(2L));
        assertEquals(403, ex.getCode());
    }

    @Test
    void 缺少用户ID返回401() {
        BizException ex = assertThrows(BizException.class, () -> authService.currentUser(null));
        assertEquals(401, ex.getCode());
    }
}
