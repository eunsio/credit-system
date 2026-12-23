package cn.in12.gateway.filter;

import org.springframework.cloud.context.config.annotation.RefreshScope;
import org.springframework.cloud.gateway.filter.GatewayFilterChain;
import org.springframework.cloud.gateway.filter.GlobalFilter;
import org.springframework.core.Ordered;
import org.springframework.http.HttpStatus;
import org.springframework.http.server.reactive.ServerHttpRequest;
import org.springframework.http.server.reactive.ServerHttpResponse;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;

import org.springframework.beans.factory.annotation.Value;

import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.LongSupplier;

/**
 * 登录接口网关级限流（按客户端 IP，固定时间窗口，内存计数）。
 * <p>
 * 作用：在进入认证服务前拦截暴力破解/撞库流量；认证服务内的"5 次失败锁定"仍保留作为最后一道防线。
 * 多实例部署时内存计数不共享，如需跨实例精确限流可替换为 Redis 令牌桶（Gateway RequestRateLimiter）。
 * <p>
 * 标注 {@code @RefreshScope}：阈值来自 Nacos 配置中心（credit-gateway.yml），修改后可热生效，无需重启网关。
 */
@Component
@RefreshScope
public class LoginRateLimitFilter implements GlobalFilter, Ordered {

    private static final int MAX_TRACKED_CLIENTS = 10_000;

    private final int maxPerMinute;
    private final boolean enabled;
    private final LongSupplier nowMillis;
    private final ConcurrentHashMap<String, Window> windows = new ConcurrentHashMap<>();

    @org.springframework.beans.factory.annotation.Autowired
    public LoginRateLimitFilter(
            @Value("${security.login-rate-limit.max-per-minute:20}") int maxPerMinute,
            @Value("${security.login-rate-limit.enabled:true}") boolean enabled) {
        this(maxPerMinute, enabled, System::currentTimeMillis);
    }

    LoginRateLimitFilter(int maxPerMinute, boolean enabled, LongSupplier nowMillis) {
        this.maxPerMinute = maxPerMinute;
        this.enabled = enabled;
        this.nowMillis = nowMillis;
    }

    @Override
    public Mono<Void> filter(ServerWebExchange exchange, GatewayFilterChain chain) {
        if (!enabled) {
            return chain.filter(exchange);
        }
        ServerHttpRequest request = exchange.getRequest();
        if (!"POST".equalsIgnoreCase(request.getMethod().name())
                || !"/auth/login".equals(request.getURI().getPath())) {
            return chain.filter(exchange);
        }

        String client = resolveClientIp(request);
        long now = nowMillis.getAsLong();
        evictIfNeeded(now);

        Window window = windows.compute(client, (key, old) -> {
            if (old == null || now - old.start >= 60_000L) {
                return new Window(now);
            }
            old.count.incrementAndGet();
            return old;
        });
        if (window.count.get() > maxPerMinute) {
            return tooManyRequests(exchange);
        }
        return chain.filter(exchange);
    }

    /**
     * 客户端 IP：优先取反向代理写入的 X-Real-IP（Nginx 设置，客户端不可伪造），
     * 其次 X-Forwarded-For 第一个地址，最后连接对端地址。
     */
    private String resolveClientIp(ServerHttpRequest request) {
        String realIp = request.getHeaders().getFirst("X-Real-IP");
        if (realIp != null && !realIp.isBlank()) {
            return realIp.trim();
        }
        String forwarded = request.getHeaders().getFirst("X-Forwarded-For");
        if (forwarded != null && !forwarded.isBlank()) {
            return forwarded.split(",")[0].trim();
        }
        InetSocketAddress remote = request.getRemoteAddress();
        if (remote != null && remote.getAddress() != null) {
            return remote.getAddress().getHostAddress();
        }
        return "unknown";
    }

    private void evictIfNeeded(long now) {
        if (windows.size() <= MAX_TRACKED_CLIENTS) {
            return;
        }
        windows.entrySet().removeIf(e -> now - e.getValue().start >= 60_000L);
    }

    private Mono<Void> tooManyRequests(ServerWebExchange exchange) {
        ServerHttpResponse response = exchange.getResponse();
        response.setStatusCode(HttpStatus.TOO_MANY_REQUESTS);
        response.getHeaders().add("Content-Type", "application/json;charset=UTF-8");
        response.getHeaders().add("Retry-After", "60");
        response.getHeaders().add("X-Content-Type-Options", "nosniff");
        String body = "{\"code\":429,\"message\":\"登录请求过于频繁，请稍后再试\"}";
        return response.writeWith(Mono.just(response.bufferFactory()
                .wrap(body.getBytes(StandardCharsets.UTF_8))));
    }

    @Override
    public int getOrder() {
        // 早于鉴权过滤器执行，避免暴力请求进入签名校验
        return -10;
    }

    private static final class Window {
        private final long start;
        private final AtomicInteger count = new AtomicInteger(1);

        private Window(long start) {
            this.start = start;
        }
    }
}
