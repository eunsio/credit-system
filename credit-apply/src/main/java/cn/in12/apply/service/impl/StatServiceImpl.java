package cn.in12.apply.service.impl;

import cn.in12.apply.client.UserInternalClient;
import cn.in12.apply.config.CacheConfig;
import cn.in12.apply.mapper.StatMapper;
import cn.in12.apply.service.StatService;
import cn.in12.apply.vo.DashboardVO;
import cn.in12.apply.vo.StatusItem;
import cn.in12.apply.vo.StudentCreditItem;
import cn.in12.apply.vo.TopStudentItem;
import cn.in12.apply.vo.UserCreditAggregate;
import cn.in12.common.Result;
import cn.in12.common.dto.StudentBrief;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 统计服务：只查询本服务数据表（sys_credit_apply），
 * 学生/用户维度信息通过 Feign 调用 credit-user 内部接口获取，消除跨库 JOIN。
 * 用户服务不可用时降级为仅按申领表聚合（昵称/学号为空），不阻断仪表盘。
 * <p>
 * 缓存：仪表盘与学生学年汇总均为聚合查询（多次 count/group by + 跨服务取学生列表），
 * 结果按 TTL 缓存到 Redis；申领数据写操作后由 {@link cn.in12.apply.service.StatCacheEvictor} 主动清空，
 * 缓存故障时由 {@link CacheConfig} 的 CacheErrorHandler 降级为直查数据库。
 */
@Slf4j
@Service
public class StatServiceImpl implements StatService {

    private static final int TOP_N = 10;

    @Autowired
    private StatMapper statMapper;

    @Autowired
    private UserInternalClient userInternalClient;

    @Override
    @Cacheable(cacheNames = CacheConfig.CACHE_NAME, key = "'dashboard'", unless = "#result == null")
    public DashboardVO getDashboard() {
        DashboardVO vo = new DashboardVO();

        List<StudentBrief> students = fetchStudents();
        Long pendingCount = statMapper.countAppliesByStatus(0);
        Long approvedCount = statMapper.countAppliesByStatus(1);
        Long rejectedCount = statMapper.countAppliesByStatus(2);
        BigDecimal totalCredits = statMapper.totalApprovedCredits();

        Long totalStudents;
        if (students != null) {
            totalStudents = (long) students.size();
        } else {
            Long fallback = statMapper.countDistinctApplicants();
            totalStudents = fallback != null ? fallback : 0L;
        }

        vo.setTotalStudents(totalStudents);
        vo.setTotalApplies((pendingCount != null ? pendingCount : 0L)
                + (approvedCount != null ? approvedCount : 0L)
                + (rejectedCount != null ? rejectedCount : 0L));
        vo.setPendingCount(pendingCount != null ? pendingCount : 0L);
        vo.setApprovedCount(approvedCount != null ? approvedCount : 0L);
        vo.setRejectedCount(rejectedCount != null ? rejectedCount : 0L);
        vo.setTotalCredits(totalCredits != null ? totalCredits : BigDecimal.ZERO);

        List<StatusItem> statusDistribution = Arrays.asList(
                new StatusItem("待审核", vo.getPendingCount()),
                new StatusItem("已批准", vo.getApprovedCount()),
                new StatusItem("已驳回", vo.getRejectedCount())
        );
        vo.setStatusDistribution(statusDistribution);

        vo.setYearStats(statMapper.yearStats());
        vo.setGradeStats(statMapper.gradeStats());
        vo.setTopStudents(buildTopStudents(statMapper.creditByUser(null), students));

        return vo;
    }

    @Override
    @Cacheable(cacheNames = CacheConfig.CACHE_NAME,
            key = "'students:' + T(cn.in12.apply.service.impl.StatServiceImpl).cacheYearKey(#academicYear)",
            unless = "#result == null")
    public List<StudentCreditItem> studentCredits(String academicYear) {
        String year = normalizeYear(academicYear);
        List<UserCreditAggregate> aggregates = statMapper.creditByUser(year);
        List<StudentBrief> students = fetchStudents();

        if (students == null) {
            // 降级：用户服务不可用时，仅返回申领表中出现过的学生聚合结果
            List<StudentCreditItem> fallback = new ArrayList<>();
            if (aggregates != null) {
                for (UserCreditAggregate a : aggregates) {
                    StudentCreditItem item = new StudentCreditItem();
                    item.setUserId(a.getUserId());
                    item.setAwardCount(a.getAwardCount());
                    item.setTotalCredits(a.getTotalCredits());
                    fallback.add(item);
                }
            }
            return fallback;
        }

        Map<Long, UserCreditAggregate> byUser = new HashMap<>();
        if (aggregates != null) {
            for (UserCreditAggregate a : aggregates) {
                byUser.put(a.getUserId(), a);
            }
        }

        List<StudentCreditItem> result = new ArrayList<>(students.size());
        for (StudentBrief s : students) {
            StudentCreditItem item = new StudentCreditItem();
            item.setUserId(s.getId());
            item.setNickname(s.getNickname());
            item.setUsername(s.getUsername());
            item.setPhone(s.getPhone());
            item.setAvatar(s.getAvatar());
            UserCreditAggregate a = byUser.get(s.getId());
            item.setAwardCount(a != null && a.getAwardCount() != null ? a.getAwardCount() : 0L);
            item.setTotalCredits(a != null && a.getTotalCredits() != null ? a.getTotalCredits() : BigDecimal.ZERO);
            result.add(item);
        }
        result.sort(Comparator.comparing(StudentCreditItem::getTotalCredits,
                        Comparator.nullsFirst(Comparator.naturalOrder()))
                .reversed()
                .thenComparing(StudentCreditItem::getUserId, Comparator.nullsLast(Comparator.naturalOrder())));
        return result;
    }

    private List<TopStudentItem> buildTopStudents(List<UserCreditAggregate> aggregates, List<StudentBrief> students) {
        List<TopStudentItem> items = new ArrayList<>();
        if (aggregates == null) {
            return items;
        }
        Map<Long, StudentBrief> briefById = new HashMap<>();
        if (students != null) {
            for (StudentBrief s : students) {
                briefById.put(s.getId(), s);
            }
        }
        for (UserCreditAggregate a : aggregates) {
            TopStudentItem item = new TopStudentItem();
            item.setUserId(a.getUserId());
            StudentBrief brief = briefById.get(a.getUserId());
            item.setNickname(brief != null ? brief.getNickname() : null);
            item.setUsername(brief != null ? brief.getUsername() : null);
            item.setTotalCredits(a.getTotalCredits());
            items.add(item);
        }
        items.sort(Comparator.comparing(TopStudentItem::getTotalCredits,
                        Comparator.nullsFirst(Comparator.naturalOrder()))
                .reversed()
                .thenComparing(TopStudentItem::getUserId, Comparator.nullsLast(Comparator.naturalOrder())));
        return items.size() > TOP_N ? new ArrayList<>(items.subList(0, TOP_N)) : items;
    }

    /** 拉取全部学生简要信息；失败时记录日志并返回 null 由调用方降级。 */
    private List<StudentBrief> fetchStudents() {
        try {
            Result<List<StudentBrief>> resp = userInternalClient.listStudents();
            if (resp == null || resp.getCode() == null || resp.getCode() != 200) {
                log.warn("调用用户服务获取学生列表失败: {}", resp == null ? "null" : resp.getMessage());
                return null;
            }
            return resp.getData() == null ? List.of() : resp.getData();
        } catch (Exception e) {
            log.warn("调用用户服务获取学生列表异常，统计数据降级为仅本库口径: {}", e.getMessage());
            return null;
        }
    }

    /** 供缓存 key 使用：把空值/"全部"归一化为 all，避免同一结果生成多个缓存键。 */
    public static String cacheYearKey(String academicYear) {
        if (academicYear == null || academicYear.isBlank() || "全部".equals(academicYear.trim())) {
            return "all";
        }
        return academicYear.trim();
    }

    private String normalizeYear(String academicYear) {
        return (academicYear == null || academicYear.isBlank() || "全部".equals(academicYear))
                ? null : academicYear.trim();
    }
}
