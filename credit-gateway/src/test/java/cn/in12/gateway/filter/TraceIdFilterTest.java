package cn.in12.gateway.filter;

import org.junit.jupiter.api.Test;
import org.springframework.cloud.gateway.filter.GatewayFilterChain;
import org.springframework.mock.http.server.reactive.MockServerHttpRequest;
import org.springframework.mock.web.server.MockServerWebExchange;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;

import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.*;

/**
 * 网关链路追踪过滤器测试：生成/沿用 traceId、透传下游、回写响应头。
 */
class TraceIdFilterTest {

    private final TraceIdFilter filter = new TraceIdFilter();

    @Test
    void 入口生成的traceId透传给下游并回写响应头() {
        MockServerWebExchange exchange = MockServerWebExchange.from(
                MockServerHttpRequest.get("/apply/all").build());
        AtomicReference<ServerWebExchange> seen = new AtomicReference<>();
        GatewayFilterChain chain = ex -> {
            seen.set(ex);
            return Mono.empty();
        };

        filter.filter(exchange, chain).block();

        String traceId = exchange.getResponse().getHeaders().getFirst(TraceIdFilter.HEADER);
        assertNotNull(traceId);
        assertEquals(32, traceId.length());
        assertEquals(traceId, seen.get().getRequest().getHeaders().getFirst(TraceIdFilter.HEADER));
    }

    @Test
    void 沿用请求已携带的traceId() {
        MockServerWebExchange exchange = MockServerWebExchange.from(
                MockServerHttpRequest.get("/x").header(TraceIdFilter.HEADER, "trace-abc").build());
        AtomicReference<ServerWebExchange> seen = new AtomicReference<>();
        GatewayFilterChain chain = ex -> {
            seen.set(ex);
            return Mono.empty();
        };

        filter.filter(exchange, chain).block();

        assertEquals("trace-abc", seen.get().getRequest().getHeaders().getFirst(TraceIdFilter.HEADER));
        assertEquals("trace-abc", exchange.getResponse().getHeaders().getFirst(TraceIdFilter.HEADER));
    }

    @Test
    void 顺序高于鉴权与限流过滤器() {
        assertTrue(filter.getOrder() < new LoginRateLimitFilter(20, true, System::currentTimeMillis).getOrder());
        assertTrue(filter.getOrder() < new AuthGlobalFilter(null).getOrder());
    }
}
