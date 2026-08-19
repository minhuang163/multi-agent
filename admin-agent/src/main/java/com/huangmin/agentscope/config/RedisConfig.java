package com.huangmin.agentscope.config;

import com.huangmin.agentscope.cache.ChatSession;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.redis.connection.RedisConnectionFactory;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.data.redis.serializer.StringRedisSerializer;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.data.redis.serializer.Jackson2JsonRedisSerializer;

/**
 * Redis 配置类。
 *
 * <p>配置 RedisTemplate，使用 Jackson2JsonRedisSerializer 序列化对象，
 * 替代默认的 JdkSerializationRedisSerializer。
 */
@Configuration
public class RedisConfig {

    @Bean
    public RedisTemplate<String, ChatSession> redisTemplate(RedisConnectionFactory connectionFactory) {
        RedisTemplate<String, ChatSession> template = new RedisTemplate<>();
        template.setConnectionFactory(connectionFactory);
        template.setKeySerializer(new StringRedisSerializer());
        Jackson2JsonRedisSerializer<ChatSession> serializer = new Jackson2JsonRedisSerializer<>(new ObjectMapper(), ChatSession.class);
        template.setValueSerializer(serializer);
        template.setHashKeySerializer(new StringRedisSerializer());
        template.setHashValueSerializer(serializer);
        template.afterPropertiesSet();
        return template;
    }
}
