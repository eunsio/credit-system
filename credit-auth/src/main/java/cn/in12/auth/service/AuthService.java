package cn.in12.auth.service;

import cn.in12.auth.mapper.AuthMapper;
import cn.in12.common.config.JwtTokenProvider;
import cn.in12.common.entity.User;
import cn.in12.common.exception.BizException;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import lombok.RequiredArgsConstructor;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * 登录认证：统一 BCrypt 校验、禁用状态拦截、登录失败限流。
 */
@Service
@RequiredArgsConstructor
public class AuthService {

    private static final String LOGIN_FAILED = "用户名或密码错误";
    private static final int MAX_FAILED_ATTEMPTS = 5;
    private static final long LOCK_MILLIS = 5 * 60 * 1000L;

    private final AuthMapper authMapper;
    private final PasswordEncoder passwordEncoder;
    private final JwtTokenProvider jwtTokenProvider;

    private final ConcurrentHashMap<String, Attempt> attempts = new ConcurrentHashMap<>();

    public Map<String, Object> login(String username, String password) {
        checkLocked(username);
        User user = authMapper.selectOne(new LambdaQueryWrapper<User>()
                .eq(User::getUsername, username));
        if (user == null || !passwordEncoder.matches(password, user.getPassword())) {
            recordFailure(username);
            throw new BizException(401, LOGIN_FAILED);
        }
        if (user.getStatus() != null && user.getStatus() == 0) {
            throw new BizException(403, "账号已被禁用，请联系管理员");
        }

        attempts.remove(username);

        Map<String, Object> claims = new HashMap<>();
        claims.put("userId", user.getId());
        claims.put("username", user.getUsername());
        claims.put("role", user.getRole());
        String token = jwtTokenProvider.createToken(claims);

        Map<String, Object> result = new HashMap<>();
        result.put("token", token);
        result.put("userId", user.getId());
        result.put("nickname", user.getNickname());
        result.put("username", user.getUsername());
        result.put("role", user.getRole());
        return result;
    }

    /**
     * 查询当前登录用户（以数据库为准，避免角色/禁用状态被本地缓存绕过）。
     */
    public User currentUser(Long userId) {
        if (userId == null) {
            throw new BizException(401, "未登录或登录状态失效");
        }
        User user = authMapper.selectById(userId);
        if (user == null) {
            throw new BizException(401, "用户不存在或登录状态失效");
        }
        if (user.getStatus() != null && user.getStatus() == 0) {
            throw new BizException(403, "账号已被禁用，请联系管理员");
        }
        user.setPassword(null);
        return user;
    }

    private void checkLocked(String username) {
        Attempt attempt = attempts.get(username);
        if (attempt != null && attempt.lockedUntil() > System.currentTimeMillis()) {
            throw new BizException(429, "登录失败次数过多，请稍后再试");
        }
    }

    private void recordFailure(String username) {
        long now = System.currentTimeMillis();
        attempts.compute(username, (key, old) -> {
            if (old == null || (old.lockedUntil() > 0 && old.lockedUntil() <= now)) {
                return new Attempt(new AtomicInteger(1), 0);
            }
            int count = old.count().incrementAndGet();
            long lockedUntil = count >= MAX_FAILED_ATTEMPTS ? now + LOCK_MILLIS : 0;
            return new Attempt(new AtomicInteger(count), lockedUntil);
        });
    }

    private record Attempt(AtomicInteger count, long lockedUntil) {
    }
}
