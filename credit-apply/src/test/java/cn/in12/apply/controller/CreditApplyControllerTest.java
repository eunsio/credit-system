package cn.in12.apply.controller;

import cn.in12.apply.dto.AuditApplyRequest;
import cn.in12.apply.dto.SubmitApplyRequest;
import cn.in12.apply.entity.CreditApply;
import cn.in12.apply.entity.AuditLog;
import cn.in12.apply.service.AuditLogService;
import cn.in12.apply.service.CreditApplyService;
import cn.in12.apply.service.StatCacheEvictor;
import cn.in12.common.context.LoginUser;
import cn.in12.common.context.LoginUserHolder;
import cn.in12.common.exception.BizException;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.LocalDateTime;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

/**
 * 申领接口的关键规则测试：身份来自登录态、学分校验、审批状态机。
 */
@ExtendWith(MockitoExtension.class)
class CreditApplyControllerTest {

    @Mock
    private CreditApplyService creditApplyService;

    @Mock
    private AuditLogService auditLogService;

    @Mock
    private StatCacheEvictor statCacheEvictor;

    @InjectMocks
    private CreditApplyController controller;

    @BeforeEach
    void setUp() {
        // 默认按学生登录
        LoginUserHolder.set(new LoginUser(2L, "student01", "STUDENT"));
    }

    @AfterEach
    void tearDown() {
        LoginUserHolder.clear();
    }

    private SubmitApplyRequest submitReq(String title, String score, String year) {
        SubmitApplyRequest req = new SubmitApplyRequest();
        req.setAwardTitle(title);
        req.setCreditScore(score == null ? null : new BigDecimal(score));
        req.setAcademicYear(year);
        return req;
    }

    private AuditApplyRequest auditReq(Long id, Integer status, String remark, String score) {
        AuditApplyRequest req = new AuditApplyRequest();
        req.setId(id);
        req.setStatus(status);
        req.setRemark(remark);
        req.setCreditScore(score == null ? null : new BigDecimal(score));
        return req;
    }

    private CreditApply existing(Long id, Long userId, int status) {
        CreditApply apply = new CreditApply();
        apply.setId(id);
        apply.setUserId(userId);
        apply.setStatus(status);
        apply.setAwardTitle("蓝桥杯省赛一等奖");
        apply.setCreditScore(new BigDecimal("2.0"));
        return apply;
    }

    // ========== 提交申领 ==========

    @Test
    void 提交申领时用户ID与状态由服务端写入() {
        when(creditApplyService.save(any(CreditApply.class))).thenReturn(true);

        controller.submitApply(submitReq("蓝桥杯省赛一等奖", "1.5", "2025-2026"));

        ArgumentCaptor<CreditApply> captor = ArgumentCaptor.forClass(CreditApply.class);
        verify(creditApplyService).save(captor.capture());
        verify(statCacheEvictor).evictAll();
        CreditApply saved = captor.getValue();
        assertEquals(2L, saved.getUserId(), "用户ID必须取自登录态");
        assertEquals(0, saved.getStatus(), "初始状态必须为待审核");
        assertNull(saved.getAuditorId());
        assertEquals(new BigDecimal("1.5"), saved.getCreditScore());
        assertEquals("2025-2026", saved.getAcademicYear());
    }

    @Test
    void 非学生角色不能提交申领() {
        LoginUserHolder.set(new LoginUser(1L, "admin", "ADMIN"));
        BizException ex = assertThrows(BizException.class,
                () -> controller.submitApply(submitReq("省赛一等奖", "1.0", null)));
        assertEquals(403, ex.getCode());
        verify(creditApplyService, never()).save(any());
    }

    @Test
    void 提交非法分值被拒绝() {
        BizException ex = assertThrows(BizException.class,
                () -> controller.submitApply(submitReq("某奖项", "1.3", null)));
        assertEquals(400, ex.getCode());
        verify(creditApplyService, never()).save(any());
    }

    @Test
    void 超过上限的分值被拒绝() {
        BizException ex = assertThrows(BizException.class,
                () -> controller.submitApply(submitReq("某奖项", "12", null)));
        assertEquals(400, ex.getCode());
    }

    @Test
    void 未填写分值时按规则自动估算() {
        when(creditApplyService.save(any(CreditApply.class))).thenReturn(true);
        controller.submitApply(submitReq("全国大学生数学建模竞赛一等奖", null, null));

        ArgumentCaptor<CreditApply> captor = ArgumentCaptor.forClass(CreditApply.class);
        verify(creditApplyService).save(captor.capture());
        assertEquals(new BigDecimal("4.0"), captor.getValue().getCreditScore());
        assertNotNull(captor.getValue().getAcademicYear(), "未填学年时应自动推算当前学年");
    }

    // ========== 审批状态机 ==========

    @Test
    void 管理员可批准待审核记录且审批人取自登录态() {
        LoginUserHolder.set(new LoginUser(1L, "admin", "ADMIN"));
        CreditApply apply = existing(10L, 2L, 0);
        when(creditApplyService.getById(10L)).thenReturn(apply);
        when(creditApplyService.updateById(any(CreditApply.class))).thenReturn(true);

        controller.auditApply(auditReq(10L, 1, "证书核验无误", "3.0"));

        ArgumentCaptor<CreditApply> captor = ArgumentCaptor.forClass(CreditApply.class);
        verify(creditApplyService).updateById(captor.capture());
        verify(statCacheEvictor).evictAll();
        CreditApply updated = captor.getValue();
        assertEquals(1, updated.getStatus());
        assertEquals(1L, updated.getAuditorId(), "审批人必须取自登录管理员");
        assertEquals(new BigDecimal("3.0"), updated.getCreditScore(), "批准时可核准分值");
        assertNotNull(updated.getAuditTime());

        ArgumentCaptor<AuditLog> logCaptor = ArgumentCaptor.forClass(AuditLog.class);
        verify(auditLogService).record(logCaptor.capture());
        AuditLog log = logCaptor.getValue();
        assertEquals("APPLY_AUDIT", log.getAction());
        assertEquals(1L, log.getActorId());
        assertEquals("admin", log.getActorName());
        assertEquals("ADMIN", log.getActorRole());
        assertEquals(10L, log.getTargetId());
        assertEquals("CREDIT_APPLY", log.getTargetType());
        assertTrue(log.getDetail().contains("批准申领"));
    }

    @Test
    void 非管理员不能审批() {
        BizException ex = assertThrows(BizException.class,
                () -> controller.auditApply(auditReq(10L, 1, "ok", null)));
        assertEquals(403, ex.getCode());
        verify(creditApplyService, never()).getById(any());
    }

    @Test
    void 已批准记录不可重复审批() {
        LoginUserHolder.set(new LoginUser(1L, "admin", "ADMIN"));
        when(creditApplyService.getById(10L)).thenReturn(existing(10L, 2L, 1));

        BizException ex = assertThrows(BizException.class,
                () -> controller.auditApply(auditReq(10L, 2, "改判", null)));
        assertEquals(409, ex.getCode());
        verify(creditApplyService, never()).updateById(any());
    }

    @Test
    void 已驳回记录允许复核通过但不允许再次驳回() {
        LoginUserHolder.set(new LoginUser(1L, "admin", "ADMIN"));
        when(creditApplyService.getById(10L)).thenReturn(existing(10L, 2L, 2));
        when(creditApplyService.updateById(any(CreditApply.class))).thenReturn(true);

        assertDoesNotThrow(() -> controller.auditApply(auditReq(10L, 1, "复核通过", null)));

        when(creditApplyService.getById(11L)).thenReturn(existing(11L, 2L, 2));
        BizException ex = assertThrows(BizException.class,
                () -> controller.auditApply(auditReq(11L, 2, "再次驳回", null)));
        assertEquals(409, ex.getCode());
    }

    @Test
    void 驳回必须填写原因() {
        LoginUserHolder.set(new LoginUser(1L, "admin", "ADMIN"));
        when(creditApplyService.getById(10L)).thenReturn(existing(10L, 2L, 0));

        BizException ex = assertThrows(BizException.class,
                () -> controller.auditApply(auditReq(10L, 2, "   ", null)));
        assertEquals(400, ex.getCode());
        verify(creditApplyService, never()).updateById(any());
    }

    @Test
    void 审批结果只能是批准或驳回() {
        LoginUserHolder.set(new LoginUser(1L, "admin", "ADMIN"));
        BizException ex = assertThrows(BizException.class,
                () -> controller.auditApply(auditReq(10L, 0, "回到待审核", null)));
        assertEquals(400, ex.getCode());
    }

    @Test
    void 审批不存在的记录返回404() {
        LoginUserHolder.set(new LoginUser(1L, "admin", "ADMIN"));
        when(creditApplyService.getById(99L)).thenReturn(null);

        BizException ex = assertThrows(BizException.class,
                () -> controller.auditApply(auditReq(99L, 1, "ok", null)));
        assertEquals(404, ex.getCode());
    }

    // ========== 越权访问 ==========

    @Test
    void 学生不能查看他人学分() {
        BizException ex = assertThrows(BizException.class, () -> controller.getTotalScore(99L));
        assertEquals(403, ex.getCode());
    }

    @Test
    void 学生不能查看他人申领记录() {
        assertThrows(BizException.class, () -> controller.getMyAllApplies(99L));
        assertThrows(BizException.class, () -> controller.getMyAwards(99L, null));
    }

    @Test
    void 学生不能撤回他人申领() {
        when(creditApplyService.getById(10L)).thenReturn(existing(10L, 99L, 0));
        BizException ex = assertThrows(BizException.class, () -> controller.withdrawApply(10L));
        assertEquals(403, ex.getCode());
        verify(creditApplyService, never()).removeById(any());
    }

    @Test
    void 已批准记录不可撤回() {
        when(creditApplyService.getById(10L)).thenReturn(existing(10L, 2L, 1));
        BizException ex = assertThrows(BizException.class, () -> controller.withdrawApply(10L));
        assertEquals(409, ex.getCode());
    }

    @Test
    void 学生可撤回本人待审核记录() {
        when(creditApplyService.getById(10L)).thenReturn(existing(10L, 2L, 0));
        controller.withdrawApply(10L);
        verify(creditApplyService).removeById(10L);
        verify(statCacheEvictor).evictAll();
    }

    @Test
    void 学生不能查看全部申领() {
        BizException ex = assertThrows(BizException.class, () -> controller.getAllApplies(1, 10, null));
        assertEquals(403, ex.getCode());
    }

    @Test
    void 学生不能删除申领记录() {
        BizException ex = assertThrows(BizException.class, () -> controller.deleteApply(10L));
        assertEquals(403, ex.getCode());
    }

    @Test
    void 管理员可按状态过滤查询全部申领() {
        LoginUserHolder.set(new LoginUser(1L, "admin", "ADMIN"));
        // lambdaQuery() 链式调用由 MyBatis-Plus 提供，此处断言守卫放行后确实发起了分页查询
        com.baomidou.mybatisplus.extension.conditions.query.LambdaQueryChainWrapper<CreditApply> chain =
                mock(com.baomidou.mybatisplus.extension.conditions.query.LambdaQueryChainWrapper.class);
        when(chain.orderByDesc(org.mockito.ArgumentMatchers.<com.baomidou.mybatisplus.core.toolkit.support.SFunction<CreditApply, ?>>any()))
                .thenReturn(chain);
        when(chain.eq(any(), any())).thenReturn(chain);
        when(chain.page(any(com.baomidou.mybatisplus.extension.plugins.pagination.Page.class)))
                .thenReturn(new com.baomidou.mybatisplus.extension.plugins.pagination.Page<>(1, 10));
        when(creditApplyService.lambdaQuery()).thenReturn(chain);

        assertDoesNotThrow(() -> controller.getAllApplies(1, 10, 0));
        verify(chain).eq(any(), any());
    }
}
