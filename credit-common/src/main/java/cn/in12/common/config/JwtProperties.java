package cn.in12.common.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * JWT 配置：密钥只能来自环境变量/配置中心，禁止写死在源码中。
 */
@Data
@ConfigurationProperties(prefix = "security.jwt")
public class JwtProperties {

    /** HMAC 签名密钥，至少 32 字节 */
    private String secret;

    /** 令牌有效期（秒），默认 24 小时 */
    private long expirationSeconds = 24 * 60 * 60L;

    /** 签发者 */
    private String issuer = "credit-system";

    /** 受众 */
    private String audience = "credit-web";
}
