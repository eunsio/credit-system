package cn.in12.apply.config;

import com.fasterxml.jackson.annotation.JsonTypeInfo;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.jsontype.impl.LaissezFaireSubTypeValidator;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.cache.Cache;
import org.springframework.cache.annotation.CachingConfigurer;
import org.springframework.cache.annotation.EnableCaching;
import org.springframework.cache.interceptor.CacheErrorHandler;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import com.fasterxml.jackson.databind.SerializationFeature;
import org.springframework.data.redis.cache.RedisCacheConfiguration;
import org.springframework.data.redis.cache.RedisCacheManager;
import org.springframework.data.redis.connection.RedisConnectionFactory;
import org.springframework.data.redis.serializer.GenericJackson2JsonRedisSerializer;
import org.springframework.data.redis.serializer.RedisSerializationContext;
import org.springframework.data.redis.serializer.StringRedisSerializer;

import java.time.Duration;

/**
 * 统计数据（看板 / 学生学分汇总）Redis 缓存配置。
 * <p>
 * 设计要点：
 * 1) 缓存值用 JSON 序列化（{@link GenericJackson2JsonRedisSerializer}），便于在 redis-cli 中直接查看与排查；
 * 2) 缓存不可用（Redis 宕机/网络抖动）时，由 {@link #errorHandler()} 记录告警并降级直查数据库，
 *    统计接口不因缓存故障返回 5xx；
 * 3) 统计数据的时效性由写操作主动失效保证（见 StatCacheEvictor），TTL 只是兜底上限。
 */
@Configuration
@EnableCaching
public class CacheConfig implements CachingConfigurer {

    public static final String CACHE_NAME = "applyStats";

    /** 看板 / 学生汇总缓存兜底过期时间；写操作会主动清空，无需等过期。 */
    public static final Duration DEFAULT_TTL = Duration.ofSeconds(60);

    private static final Logger log = LoggerFactory.getLogger(CacheConfig.class);

    @Bean
    public RedisCacheManager cacheManager(RedisConnectionFactory connectionFactory) {
        ObjectMapper mapper = new ObjectMapper();
        mapper.registerModule(new JavaTimeModule());
        // 时间按 ISO 字符串写入，避免序列化成数组导致 redis-cli 中难以阅读
        mapper.disable(SerializationFeature.WRITE_DATES_AS_TIMESTAMPS);
        // 写入类型信息，反序列化时还原为 DashboardVO / StudentCreditItem 等原始类型
        mapper.activateDefaultTyping(LaissezFaireSubTypeValidator.instance,
                ObjectMapper.DefaultTyping.NON_FINAL, JsonTypeInfo.As.PROPERTY);
        GenericJackson2JsonRedisSerializer valueSerializer = new GenericJackson2JsonRedisSerializer(mapper);

        RedisCacheConfiguration config = RedisCacheConfiguration.defaultCacheConfig()
                .entryTtl(DEFAULT_TTL)
                .computePrefixWith(name -> name + ":")
                .serializeKeysWith(RedisSerializationContext.SerializationPair
                        .fromSerializer(new StringRedisSerializer()))
                .serializeValuesWith(RedisSerializationContext.SerializationPair
                        .fromSerializer(valueSerializer))
                .disableCachingNullValues();

        return RedisCacheManager.builder(connectionFactory)
                .cacheDefaults(config)
                .build();
    }

    /**
     * 缓存异常降级：读写缓存失败时只打告警日志，让调用继续执行（读走数据库、写忽略），
     * 保证 Redis 故障不影响统计接口可用性。
     */
    @Override
    public CacheErrorHandler errorHandler() {
        return new CacheErrorHandler() {
            @Override
            public void handleCacheGetError(RuntimeException e, Cache cache, Object key) {
                log.warn("读取缓存失败，降级直查数据库: cache={}, key={}, err={}", cache.getName(), key, e.getMessage());
            }

            @Override
            public void handleCachePutError(RuntimeException e, Cache cache, Object key, Object value) {
                log.warn("写入缓存失败，已忽略: cache={}, key={}, err={}", cache.getName(), key, e.getMessage());
            }

            @Override
            public void handleCacheEvictError(RuntimeException e, Cache cache, Object key) {
                log.warn("清理缓存失败，已忽略: cache={}, key={}, err={}", cache.getName(), key, e.getMessage());
            }

            @Override
            public void handleCacheClearError(RuntimeException e, Cache cache) {
                log.warn("清空缓存失败，已忽略: cache={}, err={}", cache.getName(), e.getMessage());
            }
        };
    }
}
