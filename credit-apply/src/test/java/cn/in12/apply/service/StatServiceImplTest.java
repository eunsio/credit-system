package cn.in12.apply.service;

import cn.in12.apply.mapper.StatMapper;
import cn.in12.apply.service.impl.StatServiceImpl;
import cn.in12.apply.vo.DashboardVO;
import cn.in12.apply.vo.StudentCreditItem;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

/**
 * 统计服务测试：空值兜底、汇总口径、学年参数归一化。
 */
@ExtendWith(MockitoExtension.class)
class StatServiceImplTest {

    @Mock
    private StatMapper statMapper;

    @InjectMocks
    private StatServiceImpl statService;

    @Test
    void 仪表盘汇总各状态数量并计算总数() {
        when(statMapper.countStudents()).thenReturn(50L);
        when(statMapper.countAppliesByStatus(0)).thenReturn(3L);
        when(statMapper.countAppliesByStatus(1)).thenReturn(10L);
        when(statMapper.countAppliesByStatus(2)).thenReturn(2L);
        when(statMapper.totalApprovedCredits()).thenReturn(new BigDecimal("88.5"));

        DashboardVO vo = statService.getDashboard();

        assertEquals(50L, vo.getTotalStudents());
        assertEquals(15L, vo.getTotalApplies(), "总申领数 = 待审核 + 已批准 + 已驳回");
        assertEquals(3L, vo.getPendingCount());
        assertEquals(10L, vo.getApprovedCount());
        assertEquals(2L, vo.getRejectedCount());
        assertEquals(new BigDecimal("88.5"), vo.getTotalCredits());
        assertEquals(3, vo.getStatusDistribution().size());
        assertEquals("待审核", vo.getStatusDistribution().get(0).getStatus());
    }

    @Test
    void 统计值为空时使用零兜底() {
        when(statMapper.countStudents()).thenReturn(null);
        when(statMapper.countAppliesByStatus(any())).thenReturn(null);
        when(statMapper.totalApprovedCredits()).thenReturn(null);

        DashboardVO vo = statService.getDashboard();

        assertEquals(0L, vo.getTotalStudents());
        assertEquals(0L, vo.getTotalApplies());
        assertEquals(BigDecimal.ZERO, vo.getTotalCredits());
    }

    @Test
    void 学年参数为空或全部时不加过滤条件() {
        when(statMapper.studentCredits(null)).thenReturn(List.of());

        assertTrue(statService.studentCredits(null).isEmpty());
        assertTrue(statService.studentCredits("   ").isEmpty());
        assertTrue(statService.studentCredits("全部").isEmpty());

        verify(statMapper, times(3)).studentCredits(null);
    }

    @Test
    void 指定学年时去除空格后传给数据层() {
        StudentCreditItem item = new StudentCreditItem();
        when(statMapper.studentCredits("2025-2026")).thenReturn(List.of(item));

        List<StudentCreditItem> result = statService.studentCredits(" 2025-2026 ");

        assertEquals(1, result.size());
        verify(statMapper).studentCredits("2025-2026");
    }
}
