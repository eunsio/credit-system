package cn.in12.apply.service;

import cn.in12.apply.client.UserInternalClient;
import cn.in12.apply.config.CacheConfig;
import cn.in12.apply.mapper.StatMapper;
import cn.in12.apply.service.impl.StatServiceImpl;
import cn.in12.apply.vo.DashboardVO;
import cn.in12.common.Result;
import cn.in12.common.dto.StudentBrief;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.cache.CacheManager;
import org.springframework.cache.annotation.EnableCaching;
import org.springframework.cache.concurrent.ConcurrentMapCacheManager;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.test.context.junit.jupiter.SpringExtension;
import org.springframework.test.context.junit.jupiter.SpringJUnitConfig;

import java.math.BigDecimal;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

/**
 * 统计缓存行为测试（真实走 Spring Cache 代理 + 内存 CacheManager）：
 * 1) 相同查询第二次命中缓存，不再访问数据层；
 * 2) 缓存清空后重新查询数据；
 * 3) 空/全部学年归一化为同一缓存键。
 */
@ExtendWith(SpringExtension.class)
@SpringJUnitConfig(classes = StatCacheIntegrationTest.Config.class)
class StatCacheIntegrationTest {

    @Configuration
    @EnableCaching
    static class Config {
        @Bean
        CacheManager cacheManager() {
            return new ConcurrentMapCacheManager(CacheConfig.CACHE_NAME);
        }

        @Bean
        StatMapper statMapper() {
            return mock(StatMapper.class);
        }

        @Bean
        UserInternalClient userInternalClient() {
            return mock(UserInternalClient.class);
        }

        @Bean
        StatServiceImpl statServiceImpl() {
            return new StatServiceImpl();
        }

        @Bean
        StatCacheEvictor statCacheEvictor(CacheManager cacheManager) {
            return new StatCacheEvictor(cacheManager);
        }
    }

    @Autowired
    private StatService statService;
    @Autowired
    private StatMapper statMapper;
    @Autowired
    private UserInternalClient userInternalClient;
    @Autowired
    private StatCacheEvictor evictor;

    @BeforeEach
    void setUp() {
        reset(statMapper, userInternalClient);
        StudentBrief brief = new StudentBrief();
        brief.setId(1L);
        brief.setUsername("student01");
        brief.setNickname("张三");
        when(userInternalClient.listStudents()).thenReturn(Result.success(List.of(brief)));
        when(statMapper.countAppliesByStatus(any())).thenReturn(1L);
        when(statMapper.totalApprovedCredits()).thenReturn(new BigDecimal("5.0"));
        when(statMapper.creditByUser(any())).thenReturn(List.of());
        when(statMapper.yearStats()).thenReturn(List.of());
        when(statMapper.gradeStats()).thenReturn(List.of());
        evictor.evictAll();
    }

    @Test
    void 仪表盘第二次查询命中缓存不再访问数据层() {
        DashboardVO first = statService.getDashboard();
        DashboardVO second = statService.getDashboard();

        assertNotNull(first);
        assertEquals(1L, second.getTotalStudents());
        // 数据层只被查询一次：用户服务 1 次、状态统计每种各 1 次
        verify(userInternalClient, times(1)).listStudents();
        verify(statMapper, times(1)).countAppliesByStatus(0);
        verify(statMapper, times(1)).creditByUser(null);
    }

    @Test
    void 清空缓存后重新查询数据层() {
        statService.getDashboard();
        evictor.evictAll();
        statService.getDashboard();

        verify(userInternalClient, times(2)).listStudents();
        verify(statMapper, times(2)).countAppliesByStatus(0);
    }

    @Test
    void 空与全部学年使用同一缓存键() {
        statService.studentCredits(null);
        statService.studentCredits("   ");
        statService.studentCredits("全部");

        verify(statMapper, times(1)).creditByUser(null);
        verify(userInternalClient, times(1)).listStudents();
    }

    @Test
    void 不同学年分别缓存() {
        statService.studentCredits("2024-2025");
        statService.studentCredits("2025-2026");
        statService.studentCredits("2024-2025");

        verify(statMapper, times(1)).creditByUser("2024-2025");
        verify(statMapper, times(1)).creditByUser("2025-2026");
    }
}
