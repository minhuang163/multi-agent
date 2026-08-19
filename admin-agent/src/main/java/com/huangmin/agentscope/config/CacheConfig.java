package com.huangmin.agentscope.config;

import org.springframework.cache.CacheManager;
import org.springframework.cache.annotation.EnableCaching;
import org.springframework.cache.concurrent.ConcurrentMapCacheManager;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Spring Cache 配置类。
 *
 * <p>使用 Spring 内置的 ConcurrentMapCacheManager 作为本地缓存实现，
 * 替代自定义的 PromptCacheService。
 *
 * <p>配置说明：
 * <ul>
 *   <li>prompt-cache - 对话请求缓存</li>
 *   <li>chat-cache - 对话响应缓存</li>
 * </ul>
 *
 * <p><b>后续优化建议</b>：当 Maven 依赖下载问题解决后，可切换为 Caffeine：
 * <pre>{@code
 * @Bean
 * public CacheManager cacheManager() {
 *     CaffeineCacheManager cacheManager = new CaffeineCacheManager();
 *     cacheManager.setCaffeine(Caffeine.newBuilder()
 *             .initialCapacity(100)
 *             .maximumSize(1000)
 *             .expireAfterWrite(5, TimeUnit.MINUTES));
 *     cacheManager.setCacheNames(List.of("prompt-cache", "chat-cache"));
 *     return cacheManager;
 * }
 * }</pre>
 */
@Configuration
@EnableCaching
public class CacheConfig {

    @Bean
    public CacheManager cacheManager() {
        ConcurrentMapCacheManager cacheManager = new ConcurrentMapCacheManager();
        cacheManager.setCacheNames(java.util.List.of("prompt-cache", "chat-cache"));
        return cacheManager;
    }
}
