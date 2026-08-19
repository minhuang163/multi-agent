package com.huangmin.agentscope.cache;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.cache.annotation.CacheEvict;
import org.springframework.cache.annotation.CachePut;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.stereotype.Service;

/**
 * 对话请求缓存服务。
 *
 * <p>基于 Spring Cache + Caffeine 实现，替代原有的自定义缓存实现。
 * 使用 {@link Cacheable}、{@link CachePut}、{@link CacheEvict} 注解实现声明式缓存。
 *
 * <p>优势：
 * <ul>
 *   <li>声明式缓存，代码更简洁</li>
 *   <li>Caffeine 提供更好的并发性能和内存管理</li>
 *   <li>支持多种缓存实现（Caffeine、Redis、EhCache）切换</li>
 *   <li>自动统计缓存命中率等指标</li>
 * </ul>
 */
@Service
public class PromptCacheService {

    private static final Logger log = LoggerFactory.getLogger(PromptCacheService.class);

    /**
     * 获取缓存的响应。
     *
     * @param cacheKey 缓存键
     * @param enabled 是否启用缓存
     * @return 缓存的响应，未命中返回 null
     */
    @Cacheable(
            value = "prompt-cache",
            key = "#cacheKey",
            unless = "#result == null",
            condition = "#enabled")
    public String get(String cacheKey, boolean enabled) {
        log.debug("Cache miss for key: {}", truncate(cacheKey));
        return null;
    }

    /**
     * 获取缓存的响应（兼容旧接口）。
     *
     * @param cacheKey 缓存键
     * @return 缓存的响应，未命中返回 null
     */
    public String get(String cacheKey) {
        return get(cacheKey, true);
    }

    /**
     * 缓存响应。
     *
     * @param cacheKey 缓存键
     * @param response 响应内容
     * @param enabled 是否启用缓存
     * @return 响应内容
     */
    @CachePut(value = "prompt-cache", key = "#cacheKey", condition = "#enabled")
    public String put(String cacheKey, String response, boolean enabled) {
        log.debug("Cache stored for key: {}", truncate(cacheKey));
        return response;
    }

    /**
     * 缓存响应（兼容旧接口）。
     *
     * @param cacheKey 缓存键
     * @param response 响应内容
     */
    public void put(String cacheKey, String response) {
        put(cacheKey, response, true);
    }

    /**
     * 清除所有缓存。
     */
    @CacheEvict(value = "prompt-cache", allEntries = true)
    public void clear() {
        log.info("Cache cleared");
    }

    /**
     * 清除指定键的缓存。
     *
     * @param cacheKey 缓存键
     */
    @CacheEvict(value = "prompt-cache", key = "#cacheKey")
    public void evict(String cacheKey) {
        log.debug("Cache evicted for key: {}", truncate(cacheKey));
    }

    private String truncate(String str) {
        return str.length() > 50 ? str.substring(0, 50) + "..." : str;
    }
}
