package cn.in12.gateway.filter;

import cn.in12.common.config.JwtProperties;
import cn.in12.common.config.JwtTokenProvider;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.cloud.gateway.filter.GatewayFilterChain;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.mock.http.server.reactive.MockServerHttpRequest;
import org.springframework.mock.web.server.MockServerWebExchange;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;

import java.util.Map;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.*;

/**
 * 网关鉴权规则测试：白名单、JWT 校验、管理端 RBAC、身份头防伪造。
 */
class AuthGlobalFilterTest {

    private static final String SECRET = "0123456789abcdef0123456789abcdef";

    private JwtTokenProvider provider;
    private AuthGlobalFilter filter;

    @BeforeEach
    void setUp() {
        JwtProperties props = new JwtProperties();
        props.setSecret(SECRET);
        props.setExpirationSeconds(3600);
        props.setIssuer("credit-system");
        props.setAudience("credit-web");
        provider = new JwtTokenProvider(props);
        filter = new AuthGlobalFilter(provider);
    }

    private String token(long userId, String username, String role) {
        return provider.createToken(Map.of("userId", userId, "username", username, "role", role));
    }

    /** 返回被拦截时的状态码；放行时返回 null 并可通过 ref 拿到改写后的请求头。 */
    private HttpStatusCode run(MockServerHttpRequest request, AtomicReference<ServerWebExchange> ref) {
        MockServerWebExchange exchange = MockServerWebExchange.from(request);
        GatewayFilterChain chain = ex -> {
            ref.set(ex);
            return Mono.empty();
        };
        filter.filter(exchange, chain).block();
        return exchange.getResponse().getStatusCode();
    }

    private AtomicReference<ServerWebExchange> ref() {
        return new AtomicReference<>();
    }

    @Test
    void 登录接口无需Token即可放行() {
        AtomicReference<ServerWebExchange> ref = ref();
        HttpStatusCode status = run(MockServerHttpRequest.post("/auth/login").build(), ref);
        assertNull(status, "白名单路径应直接放行");
        assertNotNull(ref.get());
    }

    @Test
    void 无Token访问受保护接口返回401() {
        AtomicReference<ServerWebExchange> ref = ref();
        HttpStatusCode status = run(MockServerHttpRequest.get("/apply/my-all/2").build(), ref);
        assertEquals(HttpStatus.UNAUTHORIZED, status);
        assertNull(ref.get(), "未通过鉴权不应进入后续链路");
    }

    @Test
    void 无效Token返回401() {
        AtomicReference<ServerWebExchange> ref = ref();
        HttpStatusCode status = run(MockServerHttpRequest.get("/apply/my-all/2")
                .header("Authorization", "Bearer not-a-real-token").build(), ref);
        assertEquals(HttpStatus.UNAUTHORIZED, status);
    }

    @Test
    void 使用其他密钥签发的Token返回401() {
        JwtProperties other = new JwtProperties();
        other.setSecret("fedcba9876543210fedcba9876543210");
        other.setExpirationSeconds(3600);
        other.setIssuer("credit-system");
        other.setAudience("credit-web");
        String foreignToken = new JwtTokenProvider(other).createToken(Map.of("userId", 1L, "role", "ADMIN"));

        AtomicReference<ServerWebExchange> ref = ref();
        HttpStatusCode status = run(MockServerHttpRequest.get("/apply/all")
                .header("Authorization", "Bearer " + foreignToken).build(), ref);
        assertEquals(HttpStatus.UNAUTHORIZED, status);
    }

    @Test
    void 合法Token放行并注入身份头() {
        AtomicReference<ServerWebExchange> ref = ref();
        String token = token(2L, "student01", "STUDENT");
        HttpStatusCode status = run(MockServerHttpRequest.get("/apply/my-all/2")
                .header("Authorization", "Bearer " + token).build(), ref);

        assertNull(status);
        assertNotNull(ref.get());
        var headers = ref.get().getRequest().getHeaders();
        assertEquals("2", headers.getFirst("X-User-Id"));
        assertEquals("student01", headers.getFirst("X-Username"));
        assertEquals("STUDENT", headers.getFirst("X-Role"));
    }

    @Test
    void 客户端伪造身份头会被覆盖() {
        AtomicReference<ServerWebExchange> ref = ref();
        String token = token(2L, "student01", "STUDENT");
        HttpStatusCode status = run(MockServerHttpRequest.get("/apply/my-all/2")
                .header("Authorization", "Bearer " + token)
                .header("X-User-Id", "1")
                .header("X-Username", "admin")
                .header("X-Role", "ADMIN")
                .build(), ref);

        assertNull(status);
        var headers = ref.get().getRequest().getHeaders();
        assertEquals("2", headers.getFirst("X-User-Id"), "伪造的用户ID必须被覆盖");
        assertEquals("student01", headers.getFirst("X-Username"));
        assertEquals("STUDENT", headers.getFirst("X-Role"), "伪造的管理员角色必须被覆盖");
        assertEquals(1, headers.get("X-User-Id").size(), "不应残留重复的身份头");
    }

    @Test
    void 学生访问管理接口返回403() {
        String token = token(2L, "student01", "STUDENT");
        for (MockServerHttpRequest request : new MockServerHttpRequest[]{
                MockServerHttpRequest.get("/apply/all").header("Authorization", "Bearer " + token).build(),
                MockServerHttpRequest.put("/apply/audit").header("Authorization", "Bearer " + token).build(),
                MockServerHttpRequest.get("/user/students").header("Authorization", "Bearer " + token).build(),
                MockServerHttpRequest.post("/user/instructor").header("Authorization", "Bearer " + token).build(),
                MockServerHttpRequest.delete("/apply/delete/1").header("Authorization", "Bearer " + token).build(),
                MockServerHttpRequest.get("/apply/stat/dashboard").header("Authorization", "Bearer " + token).build(),
                MockServerHttpRequest.post("/competition/add").header("Authorization", "Bearer " + token).build()
        }) {
            AtomicReference<ServerWebExchange> ref = ref();
            HttpStatusCode status = run(request, ref);
            assertEquals(HttpStatus.FORBIDDEN, status, "应拒绝: " + request.getMethod() + " " + request.getURI().getPath());
            assertNull(ref.get());
        }
    }

    @Test
    void 管理员可访问管理接口() {
        String token = token(1L, "admin", "ADMIN");
        AtomicReference<ServerWebExchange> ref = ref();
        HttpStatusCode status = run(MockServerHttpRequest.get("/apply/all")
                .header("Authorization", "Bearer " + token).build(), ref);
        assertNull(status);
        assertNotNull(ref.get());
    }

    @Test
    void 学生可访问普通查询接口() {
        String token = token(2L, "student01", "STUDENT");
        AtomicReference<ServerWebExchange> ref = ref();
        HttpStatusCode status = run(MockServerHttpRequest.get("/competition/list")
                .header("Authorization", "Bearer " + token).build(), ref);
        assertNull(status);
        assertNotNull(ref.get());
    }

    @Test
    void 图片GET请求作为能力URL放行() {
        AtomicReference<ServerWebExchange> ref = ref();
        HttpStatusCode status = run(MockServerHttpRequest.get("/uploads/0123456789abcdef0123456789abcdef.jpg").build(), ref);
        assertNull(status, "GET /uploads/** 应放行（浏览器 img 请求不带头）");
    }

    @Test
    void 图片DELETE请求仍需鉴权() {
        AtomicReference<ServerWebExchange> ref = ref();
        HttpStatusCode status = run(MockServerHttpRequest.delete("/uploads/0123456789abcdef0123456789abcdef.jpg").build(), ref);
        assertEquals(HttpStatus.UNAUTHORIZED, status);
    }

    @Test
    void 文档路径放行() {
        AtomicReference<ServerWebExchange> ref = ref();
        assertNull(run(MockServerHttpRequest.get("/doc.html").build(), ref));
        assertNull(run(MockServerHttpRequest.get("/v3/api-docs").build(), ref()));
        assertNull(run(MockServerHttpRequest.get("/credit-auth/v3/api-docs").build(), ref()));
    }

    @Test
    void 健康检查探针无需Token即可放行() {
        AtomicReference<ServerWebExchange> ref = ref();
        assertNull(run(MockServerHttpRequest.get("/actuator/health").build(), ref), "存活探针应放行");
        assertNotNull(ref.get());
        assertNull(run(MockServerHttpRequest.get("/actuator/health/liveness").build(), ref()));
        assertNull(run(MockServerHttpRequest.get("/actuator/health/readiness").build(), ref()));
    }

    @Test
    void 内部接口禁止外部访问即使携带管理员Token() {
        AtomicReference<ServerWebExchange> ref = ref();
        String admin = token(1, "admin", "ADMIN");
        HttpStatusCode status = run(MockServerHttpRequest.get("/user/internal/students")
                .header("Authorization", "Bearer " + admin).build(), ref);
        assertEquals(HttpStatus.FORBIDDEN, status, "内部接口不允许外部经网关访问");
        assertNull(ref.get(), "内部接口不应进入后续链路");
        assertEquals(HttpStatus.FORBIDDEN, run(MockServerHttpRequest.get("/auth/internal/anything").build(), ref));
    }

    @Test
    void 其他actuator端点仍需鉴权() {
        AtomicReference<ServerWebExchange> ref = ref();
        assertEquals(HttpStatus.UNAUTHORIZED, run(MockServerHttpRequest.get("/actuator").build(), ref));
        assertEquals(HttpStatus.UNAUTHORIZED, run(MockServerHttpRequest.get("/actuator/metrics").build(), ref));
        assertEquals(HttpStatus.UNAUTHORIZED, run(MockServerHttpRequest.get("/actuator/info").build(), ref));
    }
}
