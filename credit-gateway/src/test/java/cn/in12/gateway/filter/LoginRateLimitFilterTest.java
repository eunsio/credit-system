package cn.in12.gateway.filter;

import org.junit.jupiter.api.Test;
import org.springframework.cloud.gateway.filter.GatewayFilterChain;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.mock.http.server.reactive.MockServerHttpRequest;
import org.springframework.mock.web.server.MockServerWebExchange;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;

import java.util.concurrent.atomic.AtomicLong;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.*;

/**
 * 登录限流过滤器测试：按 IP 计数、窗口过期、非登录接口与非 POST 不计数。
 */
class LoginRateLimitFilterTest {

    private final AtomicLong now = new AtomicLong(1_000_000L);

    private LoginRateLimitFilter filter(int maxPerMinute) {
        return new LoginRateLimitFilter(maxPerMinute, true, now::get);
    }

    private HttpStatusCode run(LoginRateLimitFilter filter, MockServerHttpRequest request) {
        MockServerWebExchange exchange = MockServerWebExchange.from(request);
        AtomicReference<ServerWebExchange> ref = new AtomicReference<>();
        GatewayFilterChain chain = ex -> {
            ref.set(ex);
            return Mono.empty();
        };
        filter.filter(exchange, chain).block();
        HttpStatusCode status = exchange.getResponse().getStatusCode();
        if (status == null && ref.get() == null) {
            fail("请求既未放行也未拦截");
        }
        return status;
    }

    @Test
    void 达到阈值前正常放行超过阈值返回429() {
        LoginRateLimitFilter f = filter(3);
        for (int i = 0; i < 3; i++) {
            assertNull(run(f, MockServerHttpRequest.post("/auth/login").build()), "第 " + (i + 1) + " 次应放行");
        }
        HttpStatusCode status = run(f, MockServerHttpRequest.post("/auth/login").build());
        assertEquals(HttpStatus.TOO_MANY_REQUESTS, status);
    }

    @Test
    void 不同IP独立计数() {
        LoginRateLimitFilter f = filter(1);
        assertNull(run(f, MockServerHttpRequest.post("/auth/login").header("X-Real-IP", "1.1.1.1").build()));
        assertEquals(HttpStatus.TOO_MANY_REQUESTS,
                run(f, MockServerHttpRequest.post("/auth/login").header("X-Real-IP", "1.1.1.1").build()));
        assertNull(run(f, MockServerHttpRequest.post("/auth/login").header("X-Real-IP", "2.2.2.2").build()),
                "其他 IP 不应受影响");
    }

    @Test
    void 优先按XRealIP识别客户端() {
        LoginRateLimitFilter f = filter(1);
        assertNull(run(f, MockServerHttpRequest.post("/auth/login")
                .header("X-Real-IP", "10.0.0.1")
                .header("X-Forwarded-For", "9.9.9.9, 8.8.8.8").build()));
        // X-Forwarded-For 伪造为另一个地址也不能绕过 X-Real-IP 的计数
        assertEquals(HttpStatus.TOO_MANY_REQUESTS, run(f, MockServerHttpRequest.post("/auth/login")
                .header("X-Real-IP", "10.0.0.1")
                .header("X-Forwarded-For", "7.7.7.7").build()));
    }

    @Test
    void 无代理头时取XForwardedFor首个地址() {
        LoginRateLimitFilter f = filter(1);
        assertNull(run(f, MockServerHttpRequest.post("/auth/login").header("X-Forwarded-For", "5.5.5.5, 6.6.6.6").build()));
        assertEquals(HttpStatus.TOO_MANY_REQUESTS,
                run(f, MockServerHttpRequest.post("/auth/login").header("X-Forwarded-For", "5.5.5.5").build()));
    }

    @Test
    void 一分钟后窗口自动重置() {
        LoginRateLimitFilter f = filter(1);
        assertNull(run(f, MockServerHttpRequest.post("/auth/login").header("X-Real-IP", "1.1.1.1").build()));
        assertEquals(HttpStatus.TOO_MANY_REQUESTS,
                run(f, MockServerHttpRequest.post("/auth/login").header("X-Real-IP", "1.1.1.1").build()));

        now.addAndGet(60_000L);
        assertNull(run(f, MockServerHttpRequest.post("/auth/login").header("X-Real-IP", "1.1.1.1").build()),
                "窗口过期后应恢复放行");
    }

    @Test
    void 非登录接口与非POST请求不计入限流() {
        LoginRateLimitFilter f = filter(1);
        for (int i = 0; i < 5; i++) {
            assertNull(run(f, MockServerHttpRequest.get("/auth/login").build()), "GET 不计入");
            assertNull(run(f, MockServerHttpRequest.post("/apply/submit").build()), "非登录路径不计入");
        }
        assertNull(run(f, MockServerHttpRequest.post("/auth/login").build()), "真正登录仍可放行");
        assertEquals(HttpStatus.TOO_MANY_REQUESTS, run(f, MockServerHttpRequest.post("/auth/login").build()));
    }

    @Test
    void 过滤器顺序早于鉴权过滤器() {
        assertTrue(filter(1).getOrder() < new AuthGlobalFilter(null).getOrder());
    }
}
