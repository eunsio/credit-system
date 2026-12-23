package cn.in12.gateway.filter;

import cn.in12.common.config.JwtProperties;
import cn.in12.common.config.JwtTokenProvider;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatusCode;
import org.springframework.mock.http.server.reactive.MockServerHttpRequest;
import org.springframework.mock.web.server.MockServerWebExchange;
import org.springframework.web.server.WebFilterChain;
import reactor.core.publisher.Mono;

import java.util.Map;
import java.util.concurrent.atomic.AtomicBoolean;

import static org.junit.jupiter.api.Assertions.*;

/**
 * 网关自身 Actuator 端点防护测试：健康检查放行，监控端点仅 ADMIN 可访问。
 */
class ActuatorGuardWebFilterTest {

    private static final String SECRET = "0123456789abcdef0123456789abcdef";

    private JwtTokenProvider provider;
    private ActuatorGuardWebFilter filter;

    @BeforeEach
    void setUp() {
        JwtProperties props = new JwtProperties();
        props.setSecret(SECRET);
        props.setExpirationSeconds(3600);
        props.setIssuer("credit-system");
        props.setAudience("credit-web");
        provider = new JwtTokenProvider(props);
        filter = new ActuatorGuardWebFilter(provider);
    }

    private String token(String role) {
        return provider.createToken(Map.of("userId", 1, "username", "admin", "role", role));
    }

    private HttpStatusCode run(MockServerHttpRequest request, AtomicBoolean passed) {
        MockServerWebExchange exchange = MockServerWebExchange.from(request);
        WebFilterChain chain = ex -> {
            passed.set(true);
            return Mono.empty();
        };
        filter.filter(exchange, chain).block();
        return exchange.getResponse().getStatusCode();
    }

    @Test
    void 健康检查匿名放行() {
        AtomicBoolean passed = new AtomicBoolean(false);
        HttpStatusCode status = run(MockServerHttpRequest.get("/actuator/health").build(), passed);
        assertTrue(passed.get());
        assertNull(status);
    }

    @Test
    void 监控端点未携带Token返回401() {
        AtomicBoolean passed = new AtomicBoolean(false);
        HttpStatusCode status = run(MockServerHttpRequest.get("/actuator/prometheus").build(), passed);
        assertFalse(passed.get());
        assertEquals(401, status.value());
    }

    @Test
    void 监控端点学生角色返回403() {
        AtomicBoolean passed = new AtomicBoolean(false);
        HttpStatusCode status = run(MockServerHttpRequest.get("/actuator/prometheus")
                .header("Authorization", "Bearer " + token("STUDENT")).build(), passed);
        assertFalse(passed.get());
        assertEquals(403, status.value());
    }

    @Test
    void 监控端点管理员Token放行() {
        AtomicBoolean passed = new AtomicBoolean(false);
        HttpStatusCode status = run(MockServerHttpRequest.get("/actuator/prometheus")
                .header("Authorization", "Bearer " + token("ADMIN")).build(), passed);
        assertTrue(passed.get());
        assertNull(status);
    }

    @Test
    void 普通业务路径不拦截() {
        AtomicBoolean passed = new AtomicBoolean(false);
        HttpStatusCode status = run(MockServerHttpRequest.get("/auth/login").build(), passed);
        assertTrue(passed.get());
        assertNull(status);
    }
}
