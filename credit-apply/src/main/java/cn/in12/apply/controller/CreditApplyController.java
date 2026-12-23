package cn.in12.apply.controller;

import cn.in12.apply.dto.AuditApplyRequest;
import cn.in12.apply.dto.SubmitApplyRequest;
import cn.in12.apply.entity.CreditApply;
import cn.in12.apply.entity.AuditLog;
import cn.in12.apply.service.AuditLogService;
import cn.in12.apply.service.CreditApplyService;
import cn.in12.apply.service.StatCacheEvictor;
import cn.in12.common.Result;
import cn.in12.common.context.LoginUser;
import cn.in12.common.context.LoginUserHolder;
import cn.in12.common.exception.BizException;
import cn.in12.common.util.CreditRules;
import cn.in12.common.web.AuthGuard;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

import java.math.BigDecimal;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

@Tag(name = "创新学分申领管理")
@RestController
@RequestMapping("/apply")
public class CreditApplyController {

    private static final Logger log = LoggerFactory.getLogger(CreditApplyController.class);

    private static final int STATUS_PENDING = 0;
    private static final int STATUS_APPROVED = 1;
    private static final int STATUS_REJECTED = 2;

    @Autowired
    private CreditApplyService creditApplyService;

    @Autowired
    private AuditLogService auditLogService;

    @Autowired(required = false)
    private StatCacheEvictor statCacheEvictor;

    @Value("${file.upload-dir:uploads}")
    private String uploadDir;

    private Path getUploadPath() {
        return Paths.get(uploadDir).toAbsolutePath().normalize();
    }

    /**
     * 学生自主申领创新学分：身份取自登录态，学分由服务端规则校验，状态强制为待审核。
     */
    @Operation(summary = "学生提交学分申领 (学生)")
    @PostMapping("/submit")
    public Result<String> submitApply(@Valid @RequestBody SubmitApplyRequest request) {
        LoginUser current = AuthGuard.requireStudent();

        BigDecimal score = request.getCreditScore();
        if (score == null) {
            score = CreditRules.suggestScore(request.getAwardTitle());
        }
        if (!CreditRules.isValidScore(score)) {
            throw new BizException(400, "学分分值不合法，需为 0.5 的整数倍且在 0~10 之间");
        }

        String academicYear = request.getAcademicYear();
        if (academicYear == null || academicYear.isBlank()) {
            academicYear = currentAcademicYear();
        }

        CreditApply apply = new CreditApply();
        apply.setUserId(current.userId());
        apply.setAwardTitle(request.getAwardTitle().trim());
        apply.setImageUrl(request.getImageUrl());
        apply.setCreditScore(score);
        apply.setStatus(STATUS_PENDING);
        apply.setAcademicYear(academicYear);
        apply.setAuditorId(null);
        apply.setAuditRemark(null);
        apply.setAuditTime(null);

        boolean success = creditApplyService.save(apply);
        if (success) {
            recordAudit(current, "APPLY_SUBMIT", apply.getId(),
                    "提交申领: " + apply.getAwardTitle() + "，学分 " + score + "，学年 " + academicYear);
            evictStatCache();
        }
        return success ? Result.success("申领已提交，请等待审核") : Result.error("提交失败");
    }

    /**
     * 学生查看当前创新学分拥有情况
     */
    @Operation(summary = "查询个人已获得的创新学分总分 (本人/管理员)")
    @GetMapping("/total-score/{userId}")
    public Result<BigDecimal> getTotalScore(@PathVariable("userId") Long userId) {
        AuthGuard.requireSelfOrAdmin(userId);
        List<CreditApply> list = creditApplyService.lambdaQuery()
                .eq(CreditApply::getUserId, userId)
                .eq(CreditApply::getStatus, STATUS_APPROVED)
                .list();

        BigDecimal total = list.stream()
                .map(CreditApply::getCreditScore)
                .filter(java.util.Objects::nonNull)
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        return Result.success(total);
    }

    /**
     * 学生查看当前学年内个人获奖情况
     */
    @Operation(summary = "查看个人已获奖记录 (本人/管理员)")
    @GetMapping("/my-awards")
    public Result<List<CreditApply>> getMyAwards(
            @RequestParam("userId") Long userId,
            @RequestParam(value = "academicYear", required = false) String academicYear) {
        AuthGuard.requireSelfOrAdmin(userId);
        var wrapper = creditApplyService.lambdaQuery()
                .eq(CreditApply::getUserId, userId)
                .eq(CreditApply::getStatus, STATUS_APPROVED);
        if (academicYear != null && !academicYear.isBlank()) {
            wrapper.eq(CreditApply::getAcademicYear, academicYear);
        }
        List<CreditApply> awards = wrapper.orderByDesc(CreditApply::getCreateTime).list();
        return Result.success(awards);
    }

    @Operation(summary = "查看个人全部申领记录（含待审核）(本人/管理员)")
    @GetMapping("/my-all/{userId}")
    public Result<List<CreditApply>> getMyAllApplies(@PathVariable("userId") Long userId) {
        AuthGuard.requireSelfOrAdmin(userId);
        List<CreditApply> list = creditApplyService.lambdaQuery()
                .eq(CreditApply::getUserId, userId)
                .orderByDesc(CreditApply::getCreateTime)
                .list();
        return Result.success(list);
    }

    /**
     * 管理员审批接口：审批人取自登录态；仅允许 待审核→批准/驳回，已驳回→批准（复核）。
     */
    @Operation(summary = "审批学生申领 (管理员)")
    @PutMapping("/audit")
    @Transactional(rollbackFor = Exception.class)
    public Result<String> auditApply(@Valid @RequestBody AuditApplyRequest request) {
        LoginUser admin = AuthGuard.requireAdmin();

        Integer target = request.getStatus();
        if (target == null || (target != STATUS_APPROVED && target != STATUS_REJECTED)) {
            throw new BizException(400, "审核结果只能为 1(批准) 或 2(驳回)");
        }

        CreditApply apply = creditApplyService.getById(request.getId());
        if (apply == null) {
            throw BizException.notFound("申领记录不存在");
        }

        Integer currentStatus = apply.getStatus();
        boolean allowed = (currentStatus == null || currentStatus == STATUS_PENDING)
                || (currentStatus == STATUS_REJECTED && target == STATUS_APPROVED);
        if (!allowed) {
            throw BizException.conflict("当前记录状态不允许审批或重复审批");
        }

        if (target == STATUS_APPROVED && request.getCreditScore() != null) {
            if (!CreditRules.isValidScore(request.getCreditScore())) {
                throw new BizException(400, "核准学分不合法，需为 0.5 的整数倍且在 0~10 之间");
            }
            apply.setCreditScore(request.getCreditScore());
        }

        String remark = request.getRemark();
        if (target == STATUS_REJECTED && (remark == null || remark.isBlank())) {
            throw new BizException(400, "驳回时必须填写驳回原因");
        }

        apply.setStatus(target);
        apply.setAuditRemark(remark);
        apply.setAuditorId(admin.userId());
        apply.setAuditTime(LocalDateTime.now());

        boolean success = creditApplyService.updateById(apply);
        if (success) {
            recordAudit(admin, "APPLY_AUDIT", apply.getId(),
                    (target == STATUS_APPROVED ? "批准申领" : "驳回申领")
                            + ": " + apply.getAwardTitle()
                            + (remark == null || remark.isBlank() ? "" : "，备注: " + remark));
            evictStatCache();
        }
        return success ? Result.success("审批完成") : Result.error("审批失败");
    }

    /**
     * 管理员查看所有申领记录
     */
    @Operation(summary = "查看所有申领记录 (管理员)")
    @GetMapping("/all")
    public Result<Page<CreditApply>> getAllApplies(
            @RequestParam(value = "page", defaultValue = "1") int page,
            @RequestParam(value = "size", defaultValue = "10") int size,
            @RequestParam(value = "status", required = false) Integer status) {
        AuthGuard.requireAdmin();
        var wrapper = creditApplyService.lambdaQuery()
                .orderByDesc(CreditApply::getCreateTime);
        if (status != null) {
            wrapper.eq(CreditApply::getStatus, status);
        }
        int safeSize = Math.max(1, Math.min(size, 100));
        int safePage = Math.max(page, 1);
        return Result.success(wrapper.page(new Page<>(safePage, safeSize)));
    }

    @Operation(summary = "删除申领记录（管理员，含图片清理）")
    @DeleteMapping("/delete/{id}")
    public Result<String> deleteApply(@PathVariable("id") Long id) {
        AuthGuard.requireAdmin();
        CreditApply apply = creditApplyService.getById(id);
        if (apply == null) {
            throw BizException.notFound("申领记录不存在");
        }

        cleanImages(apply.getImageUrl());

        boolean success = creditApplyService.removeById(id);
        if (success) {
            recordAudit(LoginUserHolder.get(), "APPLY_DELETE", id,
                    "管理员删除申领记录: " + apply.getAwardTitle());
            evictStatCache();
        }
        return success ? Result.success("删除成功") : Result.error("删除失败");
    }

    @Operation(summary = "撤回待审核的申领记录（学生本人）")
    @DeleteMapping("/withdraw/{id}")
    public Result<String> withdrawApply(@PathVariable("id") Long id) {
        CreditApply apply = creditApplyService.getById(id);
        if (apply == null) {
            throw BizException.notFound("申领记录不存在");
        }
        AuthGuard.requireSelfOrAdmin(apply.getUserId());
        if (apply.getStatus() == null || apply.getStatus() != STATUS_PENDING) {
            throw BizException.conflict("该申领记录状态不允许撤回");
        }

        cleanImages(apply.getImageUrl());
        creditApplyService.removeById(id);
        recordAudit(LoginUserHolder.get(), "APPLY_WITHDRAW", id,
                "学生撤回申领: " + apply.getAwardTitle());
        evictStatCache();
        return Result.success("撤回成功");
    }

    /** 清理申领记录关联的证明图片（仅允许删除上传目录下的合法文件名）。 */
    private void cleanImages(String imageUrl) {
        if (imageUrl == null || imageUrl.isBlank()) {
            return;
        }
        Path uploadPath = getUploadPath();
        for (String url : imageUrl.split(",")) {
            String trimmed = url.trim();
            if (trimmed.isEmpty()) {
                continue;
            }
            String filename = trimmed.substring(trimmed.lastIndexOf('/') + 1);
            if (!filename.matches("[a-f0-9]{32}\\.(jpg|jpeg|png|gif|webp)")) {
                continue;
            }
            try {
                Path filePath = uploadPath.resolve(filename).normalize();
                if (filePath.startsWith(uploadPath) && Files.isRegularFile(filePath)) {
                    Files.deleteIfExists(filePath);
                }
            } catch (Exception e) {
                log.warn("清理证明图片失败: {}", filename, e);
            }
        }
    }

    /** 申领数据变更后清空统计缓存（失败不影响主流程）。 */
    private void evictStatCache() {
        if (statCacheEvictor == null) {
            return;
        }
        statCacheEvictor.evictAll();
    }

    /** 记录业务审计日志（失败不影响主流程）。 */
    private void recordAudit(LoginUser actor, String action, Long targetId, String detail) {
        if (auditLogService == null || actor == null) {
            return;
        }
        AuditLog auditLog = new AuditLog();
        auditLog.setActorId(actor.userId());
        auditLog.setActorName(actor.username());
        auditLog.setActorRole(actor.role());
        auditLog.setAction(action);
        auditLog.setTargetType("CREDIT_APPLY");
        auditLog.setTargetId(targetId);
        auditLog.setDetail(detail);
        auditLog.setClientIp(resolveClientIp());
        auditLogService.record(auditLog);
    }

    private String resolveClientIp() {
        try {
            var attrs = RequestContextHolder.getRequestAttributes();
            if (attrs instanceof ServletRequestAttributes servletAttrs) {
                var request = servletAttrs.getRequest();
                String forwarded = request.getHeader("X-Forwarded-For");
                if (forwarded != null && !forwarded.isBlank()) {
                    return forwarded.split(",")[0].trim();
                }
                String realIp = request.getHeader("X-Real-IP");
                if (realIp != null && !realIp.isBlank()) {
                    return realIp.trim();
                }
                return request.getRemoteAddr();
            }
        } catch (Exception ignored) {
            // 非 Web 上下文（单元测试）忽略
        }
        return null;
    }

    /** 当前学年，如 2025-2026（9 月起算新学年）。 */
    private String currentAcademicYear() {
        LocalDate now = LocalDate.now();
        int year = now.getYear();
        if (now.getMonthValue() >= 9) {
            return year + "-" + (year + 1);
        }
        return (year - 1) + "-" + year;
    }
}
