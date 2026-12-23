package cn.in12.apply.service;

import cn.in12.apply.client.UserInternalClient;
import cn.in12.apply.mapper.StatMapper;
import cn.in12.apply.service.impl.StatServiceImpl;
import cn.in12.apply.vo.DashboardVO;
import cn.in12.apply.vo.StudentCreditItem;
import cn.in12.apply.vo.TopStudentItem;
import cn.in12.apply.vo.UserCreditAggregate;
import cn.in12.common.Result;
import cn.in12.common.dto.StudentBrief;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

/**
 * 统计服务测试：跨服务聚合、空值兜底、排序截断、用户服务异常降级、学年参数归一化。
 */
@ExtendWith(MockitoExtension.class)
class StatServiceImplTest {

    @Mock
    private StatMapper statMapper;

    @Mock
    private UserInternalClient userInternalClient;

    @InjectMocks
    private StatServiceImpl statService;

    private StudentBrief brief(long id, String username, String nickname) {
        StudentBrief b = new StudentBrief();
        b.setId(id);
        b.setUsername(username);
        b.setNickname(nickname);
        b.setPhone("1380000000" + id);
        b.setAvatar("/uploads/a.png");
        return b;
    }

    private UserCreditAggregate agg(long userId, long count, String credits) {
        UserCreditAggregate a = new UserCreditAggregate();
        a.setUserId(userId);
        a.setAwardCount(count);
        a.setTotalCredits(new BigDecimal(credits));
        return a;
    }

    private Result<List<StudentBrief>> okStudents(List<StudentBrief> list) {
        return Result.success(list);
    }

    @Test
    void 仪表盘汇总各状态数量并计算总数() {
        when(userInternalClient.listStudents()).thenReturn(okStudents(List.of(
                brief(1, "s1", "张三"), brief(2, "s2", "李四"))));
        when(statMapper.countAppliesByStatus(0)).thenReturn(3L);
        when(statMapper.countAppliesByStatus(1)).thenReturn(10L);
        when(statMapper.countAppliesByStatus(2)).thenReturn(2L);
        when(statMapper.totalApprovedCredits()).thenReturn(new BigDecimal("88.5"));
        when(statMapper.creditByUser(null)).thenReturn(List.of(agg(1, 2, "10.0"), agg(2, 1, "2.0")));

        DashboardVO vo = statService.getDashboard();

        assertEquals(2L, vo.getTotalStudents(), "学生数来自用户服务返回的学生列表");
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
        when(userInternalClient.listStudents()).thenReturn(okStudents(List.of()));
        when(statMapper.countAppliesByStatus(any())).thenReturn(null);
        when(statMapper.totalApprovedCredits()).thenReturn(null);
        when(statMapper.creditByUser(null)).thenReturn(List.of());

        DashboardVO vo = statService.getDashboard();

        assertEquals(0L, vo.getTotalStudents());
        assertEquals(0L, vo.getTotalApplies());
        assertEquals(BigDecimal.ZERO, vo.getTotalCredits());
    }

    @Test
    void 排名按学分降序并关联用户昵称与学号() {
        when(userInternalClient.listStudents()).thenReturn(okStudents(List.of(
                brief(1, "s1", "张三"), brief(2, "s2", "李四"))));
        when(statMapper.countAppliesByStatus(any())).thenReturn(0L);
        when(statMapper.totalApprovedCredits()).thenReturn(BigDecimal.ZERO);
        when(statMapper.creditByUser(null)).thenReturn(List.of(agg(2, 1, "3.0"), agg(1, 2, "9.0")));

        DashboardVO vo = statService.getDashboard();

        List<TopStudentItem> top = vo.getTopStudents();
        assertEquals(2, top.size());
        assertEquals(1L, top.get(0).getUserId());
        assertEquals("张三", top.get(0).getNickname());
        assertEquals("s1", top.get(0).getUsername());
        assertEquals(new BigDecimal("9.0"), top.get(0).getTotalCredits());
        assertEquals(2L, top.get(1).getUserId());
    }

    @Test
    void 排名超过十人时截断为前十() {
        List<StudentBrief> students = new ArrayList<>();
        List<UserCreditAggregate> aggs = new ArrayList<>();
        for (long i = 1; i <= 12; i++) {
            students.add(brief(i, "s" + i, "学生" + i));
            aggs.add(agg(i, 1, String.valueOf(i)));
        }
        when(userInternalClient.listStudents()).thenReturn(okStudents(students));
        when(statMapper.countAppliesByStatus(any())).thenReturn(0L);
        when(statMapper.totalApprovedCredits()).thenReturn(BigDecimal.ZERO);
        when(statMapper.creditByUser(null)).thenReturn(aggs);

        DashboardVO vo = statService.getDashboard();

        assertEquals(10, vo.getTopStudents().size());
        assertEquals(12L, vo.getTopStudents().get(0).getUserId(), "学分最高的排第一");
    }

    @Test
    void 用户服务异常时仪表盘降级为仅按申领表聚合() {
        when(userInternalClient.listStudents()).thenThrow(new RuntimeException("connect refused"));
        when(statMapper.countDistinctApplicants()).thenReturn(4L);
        when(statMapper.countAppliesByStatus(any())).thenReturn(0L);
        when(statMapper.totalApprovedCredits()).thenReturn(BigDecimal.ZERO);
        when(statMapper.creditByUser(null)).thenReturn(List.of(agg(1, 2, "6.0")));

        DashboardVO vo = statService.getDashboard();

        assertEquals(4L, vo.getTotalStudents(), "降级用出现过申领记录的学生数");
        assertEquals(1, vo.getTopStudents().size());
        assertNull(vo.getTopStudents().get(0).getNickname());
    }

    @Test
    void 用户服务返回非成功码时同样降级() {
        when(userInternalClient.listStudents()).thenReturn(Result.error(500, "boom"));
        when(statMapper.countDistinctApplicants()).thenReturn(0L);
        when(statMapper.countAppliesByStatus(any())).thenReturn(0L);
        when(statMapper.totalApprovedCredits()).thenReturn(BigDecimal.ZERO);
        when(statMapper.creditByUser(null)).thenReturn(List.of());

        DashboardVO vo = statService.getDashboard();

        assertEquals(0L, vo.getTotalStudents());
        assertTrue(vo.getTopStudents().isEmpty());
    }

    @Test
    void 学年参数为空或全部时不加过滤条件() {
        when(userInternalClient.listStudents()).thenReturn(okStudents(List.of()));
        when(statMapper.creditByUser(null)).thenReturn(List.of());

        assertTrue(statService.studentCredits(null).isEmpty());
        assertTrue(statService.studentCredits("   ").isEmpty());
        assertTrue(statService.studentCredits("全部").isEmpty());

        verify(statMapper, times(3)).creditByUser(null);
    }

    @Test
    void 指定学年时去除空格后传给数据层() {
        when(statMapper.creditByUser("2025-2026")).thenReturn(List.of(agg(1, 1, "2.0")));
        when(userInternalClient.listStudents()).thenReturn(okStudents(List.of(brief(1, "s1", "张三"))));

        List<StudentCreditItem> result = statService.studentCredits(" 2025-2026 ");

        assertEquals(1, result.size());
        assertEquals(new BigDecimal("2.0"), result.get(0).getTotalCredits());
        assertEquals("张三", result.get(0).getNickname());
        verify(statMapper).creditByUser("2025-2026");
    }

    @Test
    void 学生学分汇总包含全部学生并按学分降序() {
        when(statMapper.creditByUser(null)).thenReturn(List.of(agg(1, 2, "9.0"), agg(3, 1, "1.5")));
        when(userInternalClient.listStudents()).thenReturn(okStudents(List.of(
                brief(1, "s1", "张三"), brief(2, "s2", "李四"), brief(3, "s3", "王五"))));

        List<StudentCreditItem> result = statService.studentCredits(null);

        assertEquals(3, result.size());
        assertEquals(1L, result.get(0).getUserId());
        assertEquals(new BigDecimal("9.0"), result.get(0).getTotalCredits());
        assertEquals(3L, result.get(1).getUserId());
        assertEquals(new BigDecimal("1.5"), result.get(1).getTotalCredits());
        assertEquals(2L, result.get(2).getUserId());
        assertEquals(BigDecimal.ZERO, result.get(2).getTotalCredits(), "无申领记录的学生补零");
        assertEquals(0L, result.get(2).getAwardCount());
        assertEquals("s2", result.get(2).getUsername());
        assertEquals("13800000002", result.get(2).getPhone());
    }

    @Test
    void 用户服务异常时学生学分汇总降级返回申领表聚合结果() {
        when(statMapper.creditByUser(null)).thenReturn(List.of(agg(1, 2, "9.0")));
        when(userInternalClient.listStudents()).thenThrow(new RuntimeException("timeout"));

        List<StudentCreditItem> result = statService.studentCredits(null);

        assertEquals(1, result.size());
        assertEquals(1L, result.get(0).getUserId());
        assertNull(result.get(0).getUsername());
    }
}
