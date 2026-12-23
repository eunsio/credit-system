package cn.in12.apply.controller;

import cn.in12.apply.entity.AuditLog;
import cn.in12.apply.service.AuditLogService;
import cn.in12.common.context.LoginUser;
import cn.in12.common.context.LoginUserHolder;
import cn.in12.common.exception.BizException;
import com.baomidou.mybatisplus.extension.conditions.query.LambdaQueryChainWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

/**
 * 审计日志查询接口测试：仅管理员可查询、分页参数收敛、操作类型过滤。
 */
@ExtendWith(MockitoExtension.class)
class AuditLogControllerTest {

    @Mock
    private AuditLogService auditLogService;

    @InjectMocks
    private AuditLogController controller;

    @BeforeEach
    void setUp() {
        LoginUserHolder.set(new LoginUser(1L, "admin", "ADMIN"));
    }

    @AfterEach
    void tearDown() {
        LoginUserHolder.clear();
    }

    @Test
    @SuppressWarnings("unchecked")
    void 管理员可分页查询审计日志() {
        LambdaQueryChainWrapper<AuditLog> chain = mock(LambdaQueryChainWrapper.class);
        when(auditLogService.lambdaQuery()).thenReturn(chain);
        when(chain.orderByDesc(org.mockito.ArgumentMatchers.<com.baomidou.mybatisplus.core.toolkit.support.SFunction<AuditLog, ?>>any()))
                .thenReturn(chain);
        when(chain.eq(any(), any())).thenReturn(chain);
        when(chain.page(any(Page.class))).thenReturn(new Page<AuditLog>(1, 10));

        var result = controller.listAuditLogs(1, 10, "APPLY_AUDIT");

        assertEquals(200, result.getCode());
        verify(chain).eq(any(), eq("APPLY_AUDIT"));
    }

    @Test
    void 分页参数越界时被收敛() {
        LambdaQueryChainWrapper<AuditLog> chain = mock(LambdaQueryChainWrapper.class);
        when(auditLogService.lambdaQuery()).thenReturn(chain);
        when(chain.orderByDesc(org.mockito.ArgumentMatchers.<com.baomidou.mybatisplus.core.toolkit.support.SFunction<AuditLog, ?>>any()))
                .thenReturn(chain);
        when(chain.page(any(Page.class))).thenReturn(new Page<AuditLog>(1, 100));

        controller.listAuditLogs(-1, 9999, null);

        verify(chain).page(argThat((Page<AuditLog> p) -> p.getCurrent() == 1 && p.getSize() == 100));
    }

    @Test
    void 学生不能查询审计日志() {
        LoginUserHolder.set(new LoginUser(2L, "student01", "STUDENT"));
        BizException ex = assertThrows(BizException.class, () -> controller.listAuditLogs(1, 10, null));
        assertEquals(403, ex.getCode());
    }

    @Test
    void 未登录查询审计日志返回401() {
        LoginUserHolder.clear();
        assertEquals(401, assertThrows(BizException.class, () -> controller.listAuditLogs(1, 10, null)).getCode());
    }
}
