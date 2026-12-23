package cn.in12.apply.controller;

import cn.in12.apply.entity.AuditLog;
import cn.in12.apply.service.AuditLogService;
import cn.in12.common.Result;
import cn.in12.common.web.AuthGuard;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "审计日志")
@RestController
@RequestMapping("/apply/audit-logs")
@RequiredArgsConstructor
public class AuditLogController {

    private final AuditLogService auditLogService;

    @Operation(summary = "分页查询业务审计日志（管理员）")
    @GetMapping
    public Result<Page<AuditLog>> listAuditLogs(
            @RequestParam(value = "page", defaultValue = "1") int page,
            @RequestParam(value = "size", defaultValue = "10") int size,
            @RequestParam(value = "action", required = false) String action) {
        AuthGuard.requireAdmin();
        int safeSize = Math.max(1, Math.min(size, 100));
        int safePage = Math.max(page, 1);
        var wrapper = auditLogService.lambdaQuery().orderByDesc(AuditLog::getCreateTime);
        if (action != null && !action.isBlank()) {
            wrapper.eq(AuditLog::getAction, action.trim());
        }
        return Result.success(wrapper.page(new Page<>(safePage, safeSize)));
    }
}
