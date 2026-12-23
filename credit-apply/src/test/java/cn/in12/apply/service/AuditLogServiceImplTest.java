package cn.in12.apply.service;

import cn.in12.apply.entity.AuditLog;
import cn.in12.apply.mapper.AuditLogMapper;
import cn.in12.apply.service.impl.AuditLogServiceImpl;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

/**
 * 审计日志服务测试：正常写入与写入失败不影响主业务。
 */
@ExtendWith(MockitoExtension.class)
class AuditLogServiceImplTest {

    @Mock
    private AuditLogMapper auditLogMapper;

    @InjectMocks
    private AuditLogServiceImpl auditLogService;

    @Test
    void 记录审计日志时调用保存() {
        AuditLog log = new AuditLog();
        log.setAction("APPLY_SUBMIT");
        log.setTargetId(1L);

        auditLogService.record(log);

        verify(auditLogMapper).insert(log);
    }

    @Test
    void 保存异常时被吞掉不抛出() {
        AuditLog log = new AuditLog();
        log.setAction("APPLY_AUDIT");
        when(auditLogMapper.insert(any(AuditLog.class))).thenThrow(new RuntimeException("db down"));

        assertDoesNotThrow(() -> auditLogService.record(log));
    }
}
