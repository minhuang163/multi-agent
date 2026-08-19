package com.huangmin.agentscope.nacos.a2a.a2a;

import com.huangmin.agentscope.nacos.a2a.config.properties.AgentNacosProperties;
import io.agentscope.core.a2a.server.AgentScopeA2aServer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;

public class A2aServerStartupRunner implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(A2aServerStartupRunner.class);

    private final AgentScopeA2aServer agentScopeA2aServer;
    private final AgentNacosProperties nacosProperties;

    public A2aServerStartupRunner(
            AgentScopeA2aServer agentScopeA2aServer, AgentNacosProperties nacosProperties) {
        this.agentScopeA2aServer = agentScopeA2aServer;
        this.nacosProperties = nacosProperties;
    }

    @Override
    public void run(ApplicationArguments args) {
        log.info(
                "NacosProperties - enabled={}, a2a.enabled={}, serverAddr={}",
                nacosProperties.isEnabled(),
                nacosProperties.getA2a().isEnabled(),
                nacosProperties.getServerAddr());

        try {
            log.info("调用 postEndpointReady()，将自动注册 AgentCard 到 Nacos...");
            agentScopeA2aServer.postEndpointReady();
            log.info("AgentCard 已注册到 Nacos");
            log.info("AgentCard: {}", agentScopeA2aServer.getAgentCard());
        } catch (Exception e) {
            log.warn("Nacos A2A Registry 注册失败（gRPC 连接可能超时），但 HTTP 注册可能已成功: {}", e.getMessage());
            log.debug("注册异常详情", e);
        }
    }
}