package cn.in12.gateway.filter;

import cn.in12.common.config.JwtTokenProvider;
import io.jsonwebtoken.Claims;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.cloud.gateway.filter.GatewayFilterChain;
import org.springframework.cloud.gateway.filter.GlobalFilter;
import org.springframework.core.Ordered;
import org.springframework.http.HttpStatus;
import org.springframework.http.server.reactive.ServerHttpRequest;
import org.springframework.http.server.reactive.ServerHttpResponse;
import org.springframework.stereotype.Component;
import org.springframework.util.AntPathMatcher;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;

import java.nio.charset.StandardCharsets;
import java.util.List;

/**
 * 网关全局鉴权：
 * 1) 白名单放行；
 * 2) 验签 JWT；
 * 3) 按“方法 + 路径前缀”校验角色；
 * 4) 覆盖式写入 X-User-Id / X-Username / X-Role，禁止客户端伪造身份头。
 */
@Component
@Slf4j
@RequiredArgsConstructor
public class AuthGlobalFilter implements GlobalFilter, Ordered {

    private static final List<String> EXCLUDE_PATHS = List.of(
            "/auth/login",
            "/doc.html",
            "/webjars/**",
            "/v3/api-docs/**",
            "/*/v3/api-docs/**",
            "/favicon.ico",
            // 健康检查探针：容器编排与负载均衡在未携带 Token 时探测（仅暴露 UP/DOWN，不泄露细节）
            "/actuator/health",
            "/actuator/health/**"
    );

    /**
     * 方法级白名单：证明图片通过 <img src> 直接加载，浏览器不会携带 Authorization 头。
     * 文件名是 32 位随机 UUID（不可枚举），因此仅对 GET 放行，作为"能力 URL"使用。
     */
    private static final List<String> EXCLUDE_METHOD_PATHS = List.of(
            "GET /uploads/**"
    );

    /**
     * 管理端路由：仅 ADMIN 可访问。前缀以 / 结尾表示前缀匹配。
     */
    private static final List<String> ADMIN_RULES = List.of(
            "PUT /apply/audit",
            "GET /apply/all",
            "GET /apply/stat/",
            "GET /apply/audit-logs",
            "GET /actuator/prometheus",
            "DELETE /apply/delete/",
            "GET /user/students",
            "POST /user/instructor",
            "PUT /user/instructor",
            "DELETE /user/instructor/",
            "POST /competition/add",
            "PUT /competition/update",
            "DELETE /competition/"
    );

    /**
     * 服务间内部接口：只能由微服务通过 Feign 直连调用，网关禁止外部访问。
     */
    private static final List<String> INTERNAL_PATHS = List.of(
            "/user/internal/**",
            "/auth/internal/**"
    );

    private final JwtTokenProvider jwtTokenProvider;
    private final AntPathMatcher pathMatcher = new AntPathMatcher();

    @Override
    public Mono<Void> filter(ServerWebExchange exchange, GatewayFilterChain chain) {
        ServerHttpRequest request = exchange.getRequest();
        String path = request.getURI().getPath();
        String method = request.getMethod().name();

        if (isExcluded(path) || isExcluded(method, path)) {
            return chain.filter(exchange);
        }
        if (isInternalPath(path)) {
            return unauthorizedResponse(exchange, 403, "内部接口禁止外部访问");
        }

        String token = request.getHeaders().getFirst("Authorization");
        if (token == null || token.isBlank()) {
            return unauthorizedResponse(exchange, 401, "未携带Token");
        }
        if (token.startsWith("Bearer ")) {
            token = token.substring(7);
        }

        Claims claims;
        try {
            claims = jwtTokenProvider.parseToken(token);
        } catch (Exception e) {
            log.debug("Token校验失败: {}", e.getMessage());
            return unauthorizedResponse(exchange, 401, "Token无效或已过期");
        }

        String role = String.valueOf(claims.get("role"));
        if (requiresAdmin(method, path) && !"ADMIN".equals(role)) {
            return unauthorizedResponse(exchange, 403, "无权限执行该操作");
        }

        // 覆盖式写入身份头，清掉客户端可能伪造的旧值
        ServerHttpRequest mutableRequest = request.mutate()
                .headers(h -> {
                    h.remove("X-User-Id");
                    h.remove("X-Username");
                    h.remove("X-Role");
                    h.set("X-User-Id", String.valueOf(claims.get("userId")));
                    h.set("X-Username", String.valueOf(claims.get("username")));
                    h.set("X-Role", role);
                })
                .build();
        return chain.filter(exchange.mutate().request(mutableRequest).build());
    }

    private boolean isExcluded(String path) {
        for (String pattern : EXCLUDE_PATHS) {
            if (pathMatcher.match(pattern, path)) {
                return true;
            }
        }
        return false;
    }

    private boolean isInternalPath(String path) {
        for (String pattern : INTERNAL_PATHS) {
            if (pathMatcher.match(pattern, path)) {
                return true;
            }
        }
        return false;
    }

    private boolean isExcluded(String method, String path) {
        for (String rule : EXCLUDE_METHOD_PATHS) {
            int sp = rule.indexOf(' ');
            if (!rule.substring(0, sp).equalsIgnoreCase(method)) {
                continue;
            }
            if (pathMatcher.match(rule.substring(sp + 1), path)) {
                return true;
            }
        }
        return false;
    }

    private boolean requiresAdmin(String method, String path) {
        for (String rule : ADMIN_RULES) {
            int sp = rule.indexOf(' ');
            String ruleMethod = rule.substring(0, sp);
            String rulePath = rule.substring(sp + 1);
            if (!ruleMethod.equalsIgnoreCase(method)) {
                continue;
            }
            if (rulePath.endsWith("/")) {
                if (path.startsWith(rulePath)) {
                    return true;
                }
            } else if (path.equals(rulePath)) {
                return true;
            }
        }
        return false;
    }

    private Mono<Void> unauthorizedResponse(ServerWebExchange exchange, int code, String message) {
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
        return -1;
    }
}
