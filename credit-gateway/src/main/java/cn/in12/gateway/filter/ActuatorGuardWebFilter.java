package cn.in12.gateway.filter;

import cn.in12.common.config.JwtTokenProvider;
import io.jsonwebtoken.Claims;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.core.Ordered;
import org.springframework.http.HttpStatus;
import org.springframework.http.server.reactive.ServerHttpRequest;
import org.springframework.http.server.reactive.ServerHttpResponse;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ServerWebExchange;
import org.springframework.web.server.WebFilter;
import org.springframework.web.server.WebFilterChain;
import reactor.core.publisher.Mono;

import java.nio.charset.StandardCharsets;

/**
 * 网关自身 Actuator 端点防护。
 * <p>
 * 说明：Spring Cloud Gateway 的全局过滤器只作用于“被路由的请求”，
 * 网关自身暴露的 /actuator/** 由 WebFlux 端点处理器直接响应，不经过 {@link AuthGlobalFilter}。
 * 因此这里用 WebFilter 单独兜底：健康检查放行，其余（prometheus/info 等）仅允许 ADMIN 访问。
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class ActuatorGuardWebFilter implements WebFilter, Ordered {

    private final JwtTokenProvider jwtTokenProvider;

    @Override
    public Mono<Void> filter(ServerWebExchange exchange, WebFilterChain chain) {
        ServerHttpRequest request = exchange.getRequest();
        String path = request.getURI().getPath();
        if (!path.startsWith("/actuator")) {
            return chain.filter(exchange);
        }
        // 健康检查探针：容器编排在未携带 Token 时探测，必须放行
        if (path.equals("/actuator/health") || path.startsWith("/actuator/health/")) {
            return chain.filter(exchange);
        }

        String token = request.getHeaders().getFirst("Authorization");
        if (token == null || token.isBlank()) {
            return unauthorized(exchange, 401, "未携带Token");
        }
        if (token.startsWith("Bearer ")) {
            token = token.substring(7);
        }

        Claims claims;
        try {
            claims = jwtTokenProvider.parseToken(token);
        } catch (Exception e) {
            log.debug("Actuator Token校验失败: {}", e.getMessage());
            return unauthorized(exchange, 401, "Token无效或已过期");
        }
        if (!"ADMIN".equals(String.valueOf(claims.get("role")))) {
            return unauthorized(exchange, 403, "无权限访问监控端点");
        }
        return chain.filter(exchange);
    }

    private Mono<Void> unauthorized(ServerWebExchange exchange, int code, String message) {
        ServerHttpResponse response = exchange.getResponse();
        response.setStatusCode(HttpStatus.valueOf(code));
        response.getHeaders().add("Content-Type", "application/json;charset=UTF-8");
        response.getHeaders().add("X-Content-Type-Options", "nosniff");
        String body = "{\"code\":" + code + ",\"message\":\"" + message + "\"}";
        return response.writeWith(Mono.just(response.bufferFactory()
                .wrap(body.getBytes(StandardCharsets.UTF_8))));
    }

    @Override
    public int getOrder() {
        return Ordered.HIGHEST_PRECEDENCE;
    }
}
