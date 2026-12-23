package cn.in12.apply.service;

import cn.in12.apply.entity.AuditLog;
import com.baomidou.mybatisplus.extension.service.IService;

public interface AuditLogService extends IService<AuditLog> {

    /**
     * 记录一条审计日志；日志写入失败不得影响主业务，异常在实现内吞掉并告警。
     */
    void record(AuditLog log);
}
