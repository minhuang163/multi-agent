package com.huangmin.agentscope.nacos.a2a.config;

import com.huangmin.agentscope.nacos.a2a.config.properties.A2aProperties;
import io.agentscope.core.a2a.server.AgentScopeA2aServer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.cloud.context.scope.refresh.RefreshScopeRefreshedEvent;
import org.springframework.context.event.EventListener;

public class AgentCardRefreshListener {

    private static final Logger log = LoggerFactory.getLogger(AgentCardRefreshListener.class);

    private final ObjectProvider<AgentScopeA2aServer> serverProvider;
    private final ObjectProvider<A2aProperties> a2aPropertiesProvider;

    public AgentCardRefreshListener(
            ObjectProvider<AgentScopeA2aServer> serverProvider,
            ObjectProvider<A2aProperties> a2aPropertiesProvider) {
        this.serverProvider = serverProvider;
        this.a2aPropertiesProvider = a2aPropertiesProvider;
    }

    @EventListener(RefreshScopeRefreshedEvent.class)
    public void onRefreshScopeRefreshed(RefreshScopeRefreshedEvent event) {
        log.info("检测到 RefreshScope 刷新事件，准备重新注册 AgentCard 到 Nacos...");

        A2aProperties a2aProperties = a2aPropertiesProvider.getIfAvailable();
        if (a2aProperties == null) {
            log.warn("A2aProperties 不可用，跳过 AgentCard 重新注册");
            return;
        }

        AgentScopeA2aServer server = serverProvider.getIfAvailable();
        if (server == null) {
            log.error("AgentScopeA2aServer 不可用，无法重新注册 AgentCard");
            return;
        }

        try {
            log.info(
                    "重新注册 AgentCard: name={}, description={}, version={}",
                    a2aProperties.getName(),
                    a2aProperties.getDescription(),
                    a2aProperties.getVersion());
            server.postEndpointReady();
            log.info("AgentCard 已重新注册到 Nacos: {}", server.getAgentCard());
        } catch (Exception e) {
            log.error("重新注册 AgentCard 到 Nacos 失败", e);
        }
    }
}