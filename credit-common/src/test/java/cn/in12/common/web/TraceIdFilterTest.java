package cn.in12.common.web;

import jakarta.servlet.FilterChain;
import org.junit.jupiter.api.Test;
import org.slf4j.MDC;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.*;

/**
 * 链路追踪过滤器测试：透传、自动生成、超长值忽略、响应头回写、MDC 清理。
 */
class TraceIdFilterTest {

    private final TraceIdFilter filter = new TraceIdFilter();

    @Test
    void 透传请求头中的traceId并写入MDC() throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/apply/all");
        request.addHeader(TraceIdFilter.HEADER, "abc123");
        MockHttpServletResponse response = new MockHttpServletResponse();
        AtomicReference<String> inMdc = new AtomicReference<>();
        FilterChain chain = (req, res) -> inMdc.set(MDC.get(TraceIdFilter.MDC_KEY));

        filter.doFilter(request, response, chain);

        assertEquals("abc123", inMdc.get());
        assertEquals("abc123", response.getHeader(TraceIdFilter.HEADER));
        assertNull(MDC.get(TraceIdFilter.MDC_KEY), "请求结束后必须清理 MDC");
    }

    @Test
    void 未携带traceId时自动生成() throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/user/2");
        MockHttpServletResponse response = new MockHttpServletResponse();
        AtomicReference<String> inMdc = new AtomicReference<>();
        FilterChain chain = (req, res) -> inMdc.set(MDC.get(TraceIdFilter.MDC_KEY));

        filter.doFilter(request, response, chain);

        assertNotNull(inMdc.get());
        assertEquals(32, inMdc.get().length());
        assertEquals(inMdc.get(), response.getHeader(TraceIdFilter.HEADER));
    }

    @Test
    void 超长traceId被忽略重新生成() throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/x");
        request.addHeader(TraceIdFilter.HEADER, "a".repeat(100));
        MockHttpServletResponse response = new MockHttpServletResponse();
        AtomicReference<String> inMdc = new AtomicReference<>();
        FilterChain chain = (req, res) -> inMdc.set(MDC.get(TraceIdFilter.MDC_KEY));

        filter.doFilter(request, response, chain);

        assertNotNull(inMdc.get());
        assertEquals(32, inMdc.get().length());
    }

    @Test
    void 下游抛异常时仍清理MDC() throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/x");
        request.addHeader(TraceIdFilter.HEADER, "t1");
        MockHttpServletResponse response = new MockHttpServletResponse();
        FilterChain chain = (req, res) -> {
            throw new IllegalStateException("boom");
        };

        assertThrows(IllegalStateException.class, () -> filter.doFilter(request, response, chain));
        assertNull(MDC.get(TraceIdFilter.MDC_KEY));
    }
}
