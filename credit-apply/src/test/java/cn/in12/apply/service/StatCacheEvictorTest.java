package cn.in12.apply.service;

import cn.in12.apply.config.CacheConfig;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.cache.Cache;
import org.springframework.cache.CacheManager;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.mockito.Mockito.*;

/**
 * 统计缓存失效器测试：写操作后清空缓存、缓存缺失与异常时不影响主流程。
 */
@ExtendWith(MockitoExtension.class)
class StatCacheEvictorTest {

    @Mock
    private CacheManager cacheManager;

    @Mock
    private Cache cache;

    @Test
    void 调用后清空统计缓存() {
        when(cacheManager.getCache(CacheConfig.CACHE_NAME)).thenReturn(cache);
        StatCacheEvictor evictor = new StatCacheEvictor(cacheManager);

        evictor.evictAll();

        verify(cache).clear();
    }

    @Test
    void 缓存不存在时静默跳过() {
        when(cacheManager.getCache(CacheConfig.CACHE_NAME)).thenReturn(null);
        StatCacheEvictor evictor = new StatCacheEvictor(cacheManager);

        assertDoesNotThrow(evictor::evictAll);
        verifyNoInteractions(cache);
    }

    @Test
    void 清空异常被吞掉不影响业务流程() {
        when(cacheManager.getCache(CacheConfig.CACHE_NAME)).thenThrow(new RuntimeException("redis down"));
        StatCacheEvictor evictor = new StatCacheEvictor(cacheManager);

        assertDoesNotThrow(evictor::evictAll, "缓存故障不应让申领写操作失败");
    }
}
