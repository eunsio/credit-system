package cn.in12.common.config;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;
import org.junit.jupiter.api.Test;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class JwtTokenProviderTest {

    private JwtProperties props(String secret) {
        JwtProperties p = new JwtProperties();
        p.setSecret(secret);
        p.setExpirationSeconds(3600);
        p.setIssuer("credit-system");
        p.setAudience("credit-web");
        return p;
    }

    @Test
    void 缺少密钥时拒绝启动() {
        IllegalStateException ex = assertThrows(IllegalStateException.class, () -> new JwtTokenProvider(props("")));
        assertTrue(ex.getMessage().contains("JWT 密钥"));
    }

    @Test
    void 密钥过短时拒绝启动() {
        assertThrows(IllegalStateException.class, () -> new JwtTokenProvider(props("short-key")));
    }

    @Test
    void 签发后可解析且包含身份声明与标准声明() {
        JwtTokenProvider provider = new JwtTokenProvider(props("0123456789abcdef0123456789abcdef"));
        String token = provider.createToken(Map.of("userId", 7L, "username", "admin", "role", "ADMIN"));

        Claims claims = provider.parseToken(token);
        assertEquals(7, ((Number) claims.get("userId")).intValue());
        assertEquals("admin", claims.get("username"));
        assertEquals("ADMIN", claims.get("role"));
        assertEquals("credit-system", claims.getIssuer());
        assertTrue(claims.getAudience().contains("credit-web"));
        assertNotNull(claims.getId(), "应包含 jti");
        assertNotNull(claims.getExpiration());
    }

    @Test
    void 篡改载荷后验签失败() {
        JwtTokenProvider provider = new JwtTokenProvider(props("0123456789abcdef0123456789abcdef"));
        String token = provider.createToken(Map.of("userId", 1L, "role", "STUDENT"));
        String[] parts = token.split("\\.");
        String tampered = parts[0] + "." + parts[1] + "x." + parts[2];
        assertThrows(JwtException.class, () -> provider.parseToken(tampered));
    }

    @Test
    void 其他密钥签发的令牌被拒绝() {
        JwtTokenProvider issuer = new JwtTokenProvider(props("0123456789abcdef0123456789abcdef"));
        JwtTokenProvider verifier = new JwtTokenProvider(props("fedcba9876543210fedcba9876543210"));
        String token = issuer.createToken(Map.of("userId", 1L));
        assertThrows(JwtException.class, () -> verifier.parseToken(token));
    }

    @Test
    void 过期令牌被拒绝() {
        JwtProperties p = props("0123456789abcdef0123456789abcdef");
        p.setExpirationSeconds(-1);
        JwtTokenProvider provider = new JwtTokenProvider(p);
        String token = provider.createToken(Map.of("userId", 1L));
        assertThrows(JwtException.class, () -> provider.parseToken(token));
    }
}
