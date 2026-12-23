package cn.in12.common.web;

import cn.in12.common.Result;
import cn.in12.common.exception.BizException;
import jakarta.servlet.http.HttpServletRequest;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

import static org.junit.jupiter.api.Assertions.*;

class GlobalExceptionHandlerTest {

    private final GlobalExceptionHandler handler = new GlobalExceptionHandler();

    @Test
    void 业务异常按码映射HTTP状态且不泄露堆栈() {
        ResponseEntity<Result<Void>> resp = handler.handleBiz(new BizException(403, "无权限执行该操作"));
        assertEquals(HttpStatus.FORBIDDEN, resp.getStatusCode());
        assertNotNull(resp.getBody());
        assertEquals(403, resp.getBody().getCode());
        assertEquals("无权限执行该操作", resp.getBody().getMessage());
    }

    @Test
    void 未预期异常返回通用提示且不暴露内部信息() {
        HttpServletRequest req = Mockito.mock(HttpServletRequest.class);
        Mockito.when(req.getMethod()).thenReturn("GET");
        Mockito.when(req.getRequestURI()).thenReturn("/apply/test");

        ResponseEntity<Result<Void>> resp = handler.handleUnexpected(
                new NullPointerException("secret internal detail"), req);

        assertEquals(HttpStatus.INTERNAL_SERVER_ERROR, resp.getStatusCode());
        assertNotNull(resp.getBody());
        assertEquals(500, resp.getBody().getCode());
        assertEquals("系统繁忙，请稍后重试", resp.getBody().getMessage());
        assertFalse(resp.getBody().getMessage().contains("secret"));
    }
}
