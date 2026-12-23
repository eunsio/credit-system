package cn.in12.common.config;

import cn.in12.common.web.TraceIdFeignInterceptor;
import feign.RequestInterceptor;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass;
import org.springframework.context.annotation.Bean;

/**
 * 仅当引入 OpenFeign 的服务生效：注册链路 ID 透传拦截器。
 */
@AutoConfiguration
@ConditionalOnClass(RequestInterceptor.class)
public class FeignTraceAutoConfig {

    @Bean
    public RequestInterceptor traceIdFeignInterceptor() {
        return new TraceIdFeignInterceptor();
    }
}
