package cn.in12.common.config;

import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.context.annotation.Bean;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;

/**
 * 密码编码器自动配置：引入 spring-security-crypto 的服务默认获得 BCrypt 实现，
 * 服务自身声明了 PasswordEncoder Bean 时以服务为准。
 */
@AutoConfiguration
@ConditionalOnClass({BCryptPasswordEncoder.class, PasswordEncoder.class})
public class SecurityAutoConfig {

    @Bean
    @ConditionalOnMissingBean(PasswordEncoder.class)
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }
}
