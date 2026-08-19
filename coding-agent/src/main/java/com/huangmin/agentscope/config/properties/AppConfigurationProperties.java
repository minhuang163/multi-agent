package com.huangmin.agentscope.config.properties;

import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Configuration;

/**
 * 配置属性注册类。
 *
 * <p>统一启用所有配置属性类，便于集中管理和维护。
 */
@Configuration
@EnableConfigurationProperties({
    AgentProperties.class,
    LlmProperties.class,
    RedisProperties.class
})
public class AppConfigurationProperties {}