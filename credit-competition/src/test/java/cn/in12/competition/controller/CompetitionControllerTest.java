package cn.in12.competition.controller;

import cn.in12.common.context.LoginUser;
import cn.in12.common.context.LoginUserHolder;
import cn.in12.common.exception.BizException;
import cn.in12.competition.entity.Competition;
import cn.in12.competition.service.CompetitionService;
import com.baomidou.mybatisplus.extension.conditions.query.LambdaQueryChainWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDateTime;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

/**
 * 比赛信息接口测试：登录校验、管理员权限、字段与时间区间校验。
 */
@ExtendWith(MockitoExtension.class)
class CompetitionControllerTest {

    @Mock
    private CompetitionService competitionService;

    @InjectMocks
    private CompetitionController controller;

    @BeforeEach
    void setUp() {
        LoginUserHolder.set(new LoginUser(2L, "student01", "STUDENT"));
    }

    @AfterEach
    void tearDown() {
        LoginUserHolder.clear();
    }

    private Competition competition(Long id, String title) {
        Competition c = new Competition();
        c.setId(id);
        c.setTitle(title);
        c.setContent("比赛详情");
        return c;
    }

    @Test
    void 未登录不能查询比赛() {
        LoginUserHolder.clear();
        assertEquals(401, assertThrows(BizException.class, () -> controller.list(1, 10)).getCode());
    }

    @Test
    void 学生可以查询比赛列表与详情() {
        when(competitionService.getById(1L)).thenReturn(competition(1L, "蓝桥杯"));

        var detail = controller.getById(1L);
        assertEquals(200, detail.getCode());
        assertEquals("蓝桥杯", detail.getData().getTitle());
    }

    @Test
    void 查询不存在的比赛返回404() {
        when(competitionService.getById(99L)).thenReturn(null);
        assertEquals(404, assertThrows(BizException.class, () -> controller.getById(99L)).getCode());
    }

    @Test
    void 学生不能新增修改删除比赛() {
        assertEquals(403, assertThrows(BizException.class, () -> controller.add(competition(null, "x"))).getCode());
        assertEquals(403, assertThrows(BizException.class, () -> controller.update(competition(1L, "x"))).getCode());
        assertEquals(403, assertThrows(BizException.class, () -> controller.delete(1L)).getCode());
        verify(competitionService, never()).save(any());
        verify(competitionService, never()).updateById(any());
        verify(competitionService, never()).removeById(any());
    }

    @Test
    void 管理员新增时校验名称非空与长度() {
        LoginUserHolder.set(new LoginUser(1L, "admin", "ADMIN"));

        BizException blank = assertThrows(BizException.class, () -> controller.add(competition(null, "   ")));
        assertEquals(400, blank.getCode());

        String longTitle = "x".repeat(101);
        BizException tooLong = assertThrows(BizException.class, () -> controller.add(competition(null, longTitle)));
        assertEquals(400, tooLong.getCode());
        verify(competitionService, never()).save(any());
    }

    @Test
    void 新增时截止时间早于开始时间被拒绝() {
        LoginUserHolder.set(new LoginUser(1L, "admin", "ADMIN"));
        Competition c = competition(null, "挑战杯");
        c.setStartTime(LocalDateTime.of(2025, 5, 1, 0, 0));
        c.setEndTime(LocalDateTime.of(2025, 4, 1, 0, 0));

        BizException ex = assertThrows(BizException.class, () -> controller.add(c));
        assertEquals(400, ex.getCode());
        assertTrue(ex.getMessage().contains("截止日期"));
    }

    @Test
    void 管理员新增时强制清空ID并落库() {
        LoginUserHolder.set(new LoginUser(1L, "admin", "ADMIN"));
        when(competitionService.save(any(Competition.class))).thenReturn(true);

        Competition c = competition(123L, " 蓝桥杯 ");
        c.setStartTime(LocalDateTime.of(2025, 1, 1, 0, 0));
        c.setEndTime(LocalDateTime.of(2025, 12, 31, 0, 0));

        var result = controller.add(c);
        assertEquals(200, result.getCode());

        ArgumentCaptor<Competition> captor = ArgumentCaptor.forClass(Competition.class);
        verify(competitionService).save(captor.capture());
        assertNull(captor.getValue().getId(), "新增时忽略客户端传入的ID");
    }

    @Test
    void 修改时必须传ID且记录存在() {
        LoginUserHolder.set(new LoginUser(1L, "admin", "ADMIN"));

        assertEquals(400, assertThrows(BizException.class, () -> controller.update(competition(null, "x"))).getCode());

        when(competitionService.getById(99L)).thenReturn(null);
        assertEquals(404, assertThrows(BizException.class, () -> controller.update(competition(99L, "x"))).getCode());
    }

    @Test
    void 管理员可修改与删除比赛() {
        LoginUserHolder.set(new LoginUser(1L, "admin", "ADMIN"));
        when(competitionService.getById(1L)).thenReturn(competition(1L, "旧名称"));
        when(competitionService.updateById(any(Competition.class))).thenReturn(true);
        when(competitionService.removeById(1L)).thenReturn(true);

        assertEquals(200, controller.update(competition(1L, "新名称")).getCode());
        assertEquals(200, controller.delete(1L).getCode());
        verify(competitionService).updateById(any(Competition.class));
        verify(competitionService).removeById(1L);
    }

    @Test
    @SuppressWarnings("unchecked")
    void 分页参数被限制在安全范围() {
        LambdaQueryChainWrapper<Competition> chain = mock(LambdaQueryChainWrapper.class);
        when(competitionService.lambdaQuery()).thenReturn(chain);
        when(chain.orderByDesc(org.mockito.ArgumentMatchers.<com.baomidou.mybatisplus.core.toolkit.support.SFunction<Competition, ?>>any())).thenReturn(chain);
        when(chain.page(any(Page.class))).thenReturn(new Page<Competition>(1, 100));

        controller.list(-5, 9999);

        ArgumentCaptor<Page> captor = ArgumentCaptor.forClass(Page.class);
        verify(chain).page(captor.capture());
        assertEquals(1, captor.getValue().getCurrent(), "页码下限为 1");
        assertEquals(100, captor.getValue().getSize(), "每页上限为 100");
    }
}
