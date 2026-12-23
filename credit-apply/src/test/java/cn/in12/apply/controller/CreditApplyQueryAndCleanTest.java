package cn.in12.apply.controller;

import cn.in12.apply.entity.CreditApply;
import cn.in12.apply.service.CreditApplyService;
import cn.in12.apply.service.StatService;
import cn.in12.apply.vo.DashboardVO;
import cn.in12.common.context.LoginUser;
import cn.in12.common.context.LoginUserHolder;
import cn.in12.common.exception.BizException;
import com.baomidou.mybatisplus.extension.conditions.query.LambdaQueryChainWrapper;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.io.TempDir;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import java.math.BigDecimal;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

/**
 * 申领查询接口与证明图片清理测试（补充 CreditApplyControllerTest 未覆盖的读取/清理分支）。
 */
@ExtendWith(MockitoExtension.class)
class CreditApplyQueryAndCleanTest {

    @Mock
    private CreditApplyService creditApplyService;

    @InjectMocks
    private CreditApplyController controller;

    @TempDir
    Path uploadDir;

    @BeforeEach
    void setUp() {
        LoginUserHolder.set(new LoginUser(2L, "student01", "STUDENT"));
        ReflectionTestUtils.setField(controller, "uploadDir", uploadDir.toString());
    }

    @AfterEach
    void tearDown() {
        LoginUserHolder.clear();
    }

    private CreditApply apply(long id, long userId, int status, String score, String imageUrl) {
        CreditApply a = new CreditApply();
        a.setId(id);
        a.setUserId(userId);
        a.setStatus(status);
        a.setCreditScore(score == null ? null : new BigDecimal(score));
        a.setImageUrl(imageUrl);
        return a;
    }

    @Test
    @SuppressWarnings("unchecked")
    void 个人总学分仅累加已批准记录且忽略空分值() {
        LambdaQueryChainWrapper<CreditApply> chain = mock(LambdaQueryChainWrapper.class);
        when(creditApplyService.lambdaQuery()).thenReturn(chain);
        when(chain.eq(any(), any())).thenReturn(chain);
        when(chain.list()).thenReturn(List.of(
                apply(1, 2, 1, "2.0", null),
                apply(2, 2, 1, "1.5", null),
                apply(3, 2, 1, null, null)
        ));

        var result = controller.getTotalScore(2L);

        assertEquals(200, result.getCode());
        assertEquals(new BigDecimal("3.5"), result.getData());
    }

    @Test
    @SuppressWarnings("unchecked")
    void 查询个人获奖可按学年过滤() {
        LambdaQueryChainWrapper<CreditApply> chain = mock(LambdaQueryChainWrapper.class);
        when(creditApplyService.lambdaQuery()).thenReturn(chain);
        when(chain.eq(any(), any())).thenReturn(chain);
        when(chain.orderByDesc(org.mockito.ArgumentMatchers.<com.baomidou.mybatisplus.core.toolkit.support.SFunction<CreditApply, ?>>any()))
                .thenReturn(chain);
        when(chain.list()).thenReturn(List.of(apply(1, 2, 1, "2.0", null)));

        var result = controller.getMyAwards(2L, "2025-2026");

        assertEquals(200, result.getCode());
        assertEquals(1, result.getData().size());
        verify(chain, times(3)).eq(any(), any());
    }

    @Test
    @SuppressWarnings("unchecked")
    void 查询个人全部申领含待审核() {
        LambdaQueryChainWrapper<CreditApply> chain = mock(LambdaQueryChainWrapper.class);
        when(creditApplyService.lambdaQuery()).thenReturn(chain);
        when(chain.eq(any(), any())).thenReturn(chain);
        when(chain.orderByDesc(org.mockito.ArgumentMatchers.<com.baomidou.mybatisplus.core.toolkit.support.SFunction<CreditApply, ?>>any()))
                .thenReturn(chain);
        when(chain.list()).thenReturn(List.of(apply(1, 2, 0, "2.0", null)));

        assertEquals(200, controller.getMyAllApplies(2L).getCode());
    }

    @Test
    void 管理员删除记录时清理合法命名的证明图片() throws Exception {
        LoginUserHolder.set(new LoginUser(1L, "admin", "ADMIN"));
        String imgName = "0123456789abcdef0123456789abcdef.png";
        Path img = uploadDir.resolve(imgName);
        Files.write(img, new byte[]{1, 2, 3});
        String otherName = "aaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaa.jpg";
        Files.write(uploadDir.resolve(otherName), new byte[]{1});

        CreditApply apply = apply(10, 2, 1, "2.0", "/uploads/" + imgName + ",/uploads/" + otherName);
        when(creditApplyService.getById(10L)).thenReturn(apply);
        when(creditApplyService.removeById(10L)).thenReturn(true);

        var result = controller.deleteApply(10L);

        assertEquals(200, result.getCode());
        assertFalse(Files.exists(img), "合法命名的证明图片应被清理");
        assertFalse(Files.exists(uploadDir.resolve(otherName)));
    }

    @Test
    void 删除时会跳过非法文件名与不存在的文件() throws Exception {
        LoginUserHolder.set(new LoginUser(1L, "admin", "ADMIN"));
        String notUuid = "keep-me.png";
        Path keep = uploadDir.resolve(notUuid);
        Files.write(keep, new byte[]{1});

        CreditApply apply = apply(11, 2, 1, "2.0", "/uploads/" + notUuid + ",/uploads/0123456789abcdef0123456789abcdef.png,,");
        when(creditApplyService.getById(11L)).thenReturn(apply);
        when(creditApplyService.removeById(11L)).thenReturn(true);

        assertEquals(200, controller.deleteApply(11L).getCode());
        assertTrue(Files.exists(keep), "非随机命名的文件不应被删除");
    }

    @Test
    void 删除不存在的记录返回404() {
        LoginUserHolder.set(new LoginUser(1L, "admin", "ADMIN"));
        when(creditApplyService.getById(99L)).thenReturn(null);
        assertEquals(404, assertThrows(BizException.class, () -> controller.deleteApply(99L)).getCode());
        verify(creditApplyService, never()).removeById(any());
    }

    @Test
    void 学生可撤回待审核记录并清理图片() throws Exception {
        String imgName = "fedcba9876543210fedcba9876543210.jpg";
        Path img = uploadDir.resolve(imgName);
        Files.write(img, new byte[]{1});
        when(creditApplyService.getById(10L)).thenReturn(apply(10, 2, 0, "2.0", "/uploads/" + imgName));
        when(creditApplyService.removeById(10L)).thenReturn(true);

        assertEquals(200, controller.withdrawApply(10L).getCode());
        assertFalse(Files.exists(img));
        verify(creditApplyService).removeById(10L);
    }

    @Test
    void 撤回不存在的记录返回404() {
        when(creditApplyService.getById(99L)).thenReturn(null);
        assertEquals(404, assertThrows(BizException.class, () -> controller.withdrawApply(99L)).getCode());
    }

    @Test
    @SuppressWarnings("unchecked")
    void 管理员分页参数越界时被收敛() {
        LoginUserHolder.set(new LoginUser(1L, "admin", "ADMIN"));
        LambdaQueryChainWrapper<CreditApply> chain = mock(LambdaQueryChainWrapper.class);
        when(creditApplyService.lambdaQuery()).thenReturn(chain);
        when(chain.orderByDesc(org.mockito.ArgumentMatchers.<com.baomidou.mybatisplus.core.toolkit.support.SFunction<CreditApply, ?>>any()))
                .thenReturn(chain);
        when(chain.page(any(com.baomidou.mybatisplus.extension.plugins.pagination.Page.class)))
                .thenReturn(new com.baomidou.mybatisplus.extension.plugins.pagination.Page<>(1, 100));

        controller.getAllApplies(-1, 5000, null);

        ArgumentCaptor<com.baomidou.mybatisplus.extension.plugins.pagination.Page> captor =
                ArgumentCaptor.forClass(com.baomidou.mybatisplus.extension.plugins.pagination.Page.class);
        verify(chain).page(captor.capture());
        assertEquals(1, captor.getValue().getCurrent());
        assertEquals(100, captor.getValue().getSize());
    }

    @Test
    void 管理员可读取仪表盘统计() {
        LoginUserHolder.set(new LoginUser(1L, "admin", "ADMIN"));
        StatService statService = mock(StatService.class);
        StatController statController = new StatController();
        ReflectionTestUtils.setField(statController, "statService", statService);
        when(statService.getDashboard()).thenReturn(new DashboardVO());

        assertEquals(200, statController.getDashboard().getCode());
        verify(statService).getDashboard();
    }

    @Test
    void 学生不能读取仪表盘统计() {
        StatController statController = new StatController();
        BizException ex = assertThrows(BizException.class, statController::getDashboard);
        assertEquals(403, ex.getCode());
    }
}
