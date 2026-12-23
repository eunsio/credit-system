package cn.in12.apply.client;

import cn.in12.common.web.TraceIdFeignInterceptor;
import feign.RequestTemplate;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.slf4j.MDC;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Feign 链路 ID 透传测试。
 */
class TraceIdFeignInterceptorTest {

    private final TraceIdFeignInterceptor interceptor = new TraceIdFeignInterceptor();

    @AfterEach
    void tearDown() {
        MDC.clear();
    }

    @Test
    void MDC存在traceId时写入Feign请求头() {
        MDC.put("traceId", "trace-123");
        RequestTemplate template = new RequestTemplate();

        interceptor.apply(template);

        assertEquals("trace-123", template.headers().get("X-Trace-Id").iterator().next());
    }

    @Test
    void MDC无traceId时不写请求头() {
        RequestTemplate template = new RequestTemplate();

        interceptor.apply(template);

        assertFalse(template.headers().containsKey("X-Trace-Id"));
    }
}
