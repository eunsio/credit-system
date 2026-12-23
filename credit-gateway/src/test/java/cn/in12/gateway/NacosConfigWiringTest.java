package cn.in12.gateway;

import cn.in12.gateway.filter.LoginRateLimitFilter;
import org.junit.jupiter.api.Test;
import org.springframework.cloud.context.config.annotation.RefreshScope;
import org.springframework.core.io.ClassPathResource;

import java.nio.charset.StandardCharsets;

import static org.junit.jupiter.api.Assertions.*;

/**
 * 配置中心接入回归测试：保证限流过滤器保持可刷新、网关配置声明了 Nacos 配置导入。
 * <p>
 * 这两项一旦被误删，Nacos 上的配置改动将静默不生效，因此用测试锁住。
 */
class NacosConfigWiringTest {

    @Test
    void 登录限流过滤器标注RefreshScope以支持配置热更新() {
        assertNotNull(LoginRateLimitFilter.class.getAnnotation(RefreshScope.class),
                "LoginRateLimitFilter 必须标注 @RefreshScope，否则修改 Nacos 限流阈值不生效");
    }

    @Test
    void 网关配置声明从Nacos导入配置() throws Exception {
        ClassPathResource resource = new ClassPathResource("application.yml");
        String yaml = new String(resource.getInputStream().readAllBytes(), StandardCharsets.UTF_8);
        assertTrue(yaml.contains("optional:nacos:credit-gateway.yml"),
                "application.yml 必须声明 spring.config.import: optional:nacos:credit-gateway.yml");
        assertTrue(yaml.contains("refresh=true"), "配置导入需开启 refresh=true 才能热更新");
    }
}
