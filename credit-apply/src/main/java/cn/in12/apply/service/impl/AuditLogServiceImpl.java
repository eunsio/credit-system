package cn.in12.apply.service.impl;

import cn.in12.apply.entity.AuditLog;
import cn.in12.apply.mapper.AuditLogMapper;
import cn.in12.apply.service.AuditLogService;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

@Slf4j
@Service
@RequiredArgsConstructor
public class AuditLogServiceImpl extends ServiceImpl<AuditLogMapper, AuditLog> implements AuditLogService {

    private final AuditLogMapper auditLogMapper;

    @Override
    public void record(AuditLog auditLog) {
        try {
            auditLogMapper.insert(auditLog);
        } catch (Exception e) {
            log.warn("写入审计日志失败，action={}, targetId={}: {}", auditLog.getAction(),
                    auditLog.getTargetId(), e.getMessage());
        }
    }
}
