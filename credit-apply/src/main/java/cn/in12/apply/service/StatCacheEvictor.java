package cn.in12.apply.service;

import cn.in12.apply.config.CacheConfig;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.cache.Cache;
import org.springframework.cache.CacheManager;
import org.springframework.stereotype.Component;

/**
 * 统计缓存失效入口：申领数据发生写操作（提交/审批/删除/撤回）后调用，清空全部统计缓存。
 * <p>
 * 独立成 Bean 的原因：缓存失效与统计查询解耦，控制器写完数据后调用即可；
 * 内部直接调用 {@link CacheManager#getCache(String)} 清空而非依赖 {@code @CacheEvict} 代理，
 * 这样即使本类被直接 new 出来的单测场景也能验证清空逻辑；缓存故障时同样吞掉异常只记日志。
 */
@Component
@RequiredArgsConstructor
@Slf4j
public class StatCacheEvictor {

    private final CacheManager cacheManager;

    /** 清空全部统计缓存（看板 + 各学年学生汇总）。 */
    public void evictAll() {
        try {
            Cache cache = cacheManager.getCache(CacheConfig.CACHE_NAME);
            if (cache != null) {
                cache.clear();
            }
        } catch (Exception e) {
            log.warn("清空统计缓存失败，已忽略: {}", e.getMessage());
        }
    }
}
