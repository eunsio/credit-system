package cn.in12.gateway.filter;

import lombok.extern.slf4j.Slf4j;
import org.springframework.cloud.gateway.filter.GatewayFilterChain;
import org.springframework.cloud.gateway.filter.GlobalFilter;
import org.springframework.core.Ordered;
import org.springframework.http.server.reactive.ServerHttpRequest;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;

import java.util.UUID;

/**
 * 网关链路追踪：入口生成或沿用 X-Trace-Id，透传给下游服务并回写响应头，作为整条调用链的关联 ID。
 * 入口日志带 traceId（网关为响应式，ThreadLocal MDC 不稳定，下游 Servlet 服务用 MDC 输出）。
 */
@Slf4j
@Component
public class TraceIdFilter implements GlobalFilter, Ordered {

    public static final String HEADER = "X-Trace-Id";
    private static final int MAX_LENGTH = 64;

    @Override
    public Mono<Void> filter(ServerWebExchange exchange, GatewayFilterChain chain) {
        ServerHttpRequest request = exchange.getRequest();
        String traceId = request.getHeaders().getFirst(HEADER);
        if (traceId == null || traceId.isBlank() || traceId.length() > MAX_LENGTH) {
            traceId = UUID.randomUUID().toString().replace("-", "");
        }
        final String finalTraceId = traceId;

        ServerHttpRequest mutated = request.mutate()
                .headers(h -> h.set(HEADER, finalTraceId))
                .build();
        ServerWebExchange mutatedExchange = exchange.mutate().request(mutated).build();
        mutatedExchange.getResponse().getHeaders().set(HEADER, finalTraceId);

        log.info("traceId={} {} {} from {}",
                finalTraceId, request.getMethod(), request.getURI().getPath(),
                resolveClientIp(request));
        return chain.filter(mutatedExchange);
    }

    private String resolveClientIp(ServerHttpRequest request) {
        String realIp = request.getHeaders().getFirst("X-Real-IP");
        if (realIp != null && !realIp.isBlank()) {
            return realIp.trim();
        }
        String forwarded = request.getHeaders().getFirst("X-Forwarded-For");
        if (forwarded != null && !forwarded.isBlank()) {
            return forwarded.split(",")[0].trim();
        }
        return request.getRemoteAddress() == null ? "unknown" : request.getRemoteAddress().getAddress().getHostAddress();
    }

    @Override
    public int getOrder() {
        // 最先执行：保证后续过滤器/路由日志也能拿到 traceId
        return Ordered.HIGHEST_PRECEDENCE;
    }
}
