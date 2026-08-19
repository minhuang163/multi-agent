package com.huangmin.agentscope.nacos.a2a.config;

import com.alibaba.nacos.api.PropertyKeyConst;
import com.alibaba.nacos.api.ai.AiFactory;
import com.alibaba.nacos.api.ai.AiService;
import com.alibaba.nacos.api.exception.NacosException;
import com.huangmin.agentscope.nacos.a2a.a2a.A2aAgentRunner;
import com.huangmin.agentscope.nacos.a2a.a2a.A2aServerStartupRunner;
import com.huangmin.agentscope.nacos.a2a.config.properties.A2aProperties;
import com.huangmin.agentscope.nacos.a2a.config.properties.AgentNacosProperties;
import io.agentscope.core.a2a.server.AgentScopeA2aServer;
import io.agentscope.core.a2a.server.card.ConfigurableAgentCard;
import io.agentscope.core.a2a.server.transport.DeploymentProperties;
import io.agentscope.core.a2a.server.transport.TransportProperties;
import io.agentscope.core.nacos.a2a.registry.NacosAgentRegistry;
import java.util.List;
import java.util.Properties;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.autoconfigure.condition.ConditionalOnWebApplication;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;

@AutoConfiguration
@ConditionalOnWebApplication
@ConditionalOnClass(AgentScopeA2aServer.class)
@ConditionalOnProperty(
        prefix = "agentscope.nacos",
        name = "enabled",
        havingValue = "true",
        matchIfMissing = true)
@EnableConfigurationProperties({A2aProperties.class, AgentNacosProperties.class})
public class NacosA2aAutoConfiguration {

    private static final Logger log = LoggerFactory.getLogger(NacosA2aAutoConfiguration.class);

    @Bean
    @ConditionalOnMissingBean
    public AgentScopeA2aServer agentScopeA2aServer(
            A2aAgentRunner runner,
            A2aProperties a2aProperties,
            AgentNacosProperties nacosProperties) {

        TransportProperties transportProperties =
                TransportProperties.builder("JSONRPC")
                        .host(a2aProperties.getHost())
                        .port(a2aProperties.getPort())
                        .path(a2aProperties.getPath())
                        .build();

        ConfigurableAgentCard agentCard =
                new ConfigurableAgentCard.Builder()
                        .name(a2aProperties.getName())
                        .description(a2aProperties.getDescription())
                        .version(a2aProperties.getVersion())
                        .preferredTransport("JSONRPC")
                        .defaultInputModes(List.of("text/plain"))
                        .defaultOutputModes(List.of("text/plain"))
                        .build();

        DeploymentProperties deploymentProperties =
                new DeploymentProperties(
                        a2aProperties.getHost(),
                        a2aProperties.getPort(),
                        a2aProperties.getPath());

        log.info(
                "AgentScopeA2aServer 配置完成: host={}, port={}, path={}",
                a2aProperties.getHost(),
                a2aProperties.getPort(),
                a2aProperties.getPath());

        Properties properties = new Properties();
        properties.put(PropertyKeyConst.SERVER_ADDR, nacosProperties.getServerAddr());
        properties.put(PropertyKeyConst.NAMESPACE, nacosProperties.getNamespace());

        try {
            AiService aiService = AiFactory.createAiService(properties);
            return AgentScopeA2aServer.builder(runner)
                    .withTransport(transportProperties)
                    .agentCard(agentCard)
                    .deploymentProperties(deploymentProperties)
                    .withAgentRegistry(NacosAgentRegistry.builder(aiService).build())
                    .build();
        } catch (NacosException e) {
            log.error("创建 Nacos AI Service 失败", e);
            throw new RuntimeException("创建 Nacos AI Service 失败", e);
        }
    }

    @Bean
    @ConditionalOnMissingBean
    public A2aServerStartupRunner a2aServerStartupRunner(
            AgentScopeA2aServer agentScopeA2aServer,
            AgentNacosProperties nacosProperties) {
        return new A2aServerStartupRunner(agentScopeA2aServer, nacosProperties);
    }

    @Bean
    @ConditionalOnMissingBean
    public AgentCardRefreshListener agentCardRefreshListener(
            ObjectProvider<AgentScopeA2aServer> serverProvider,
            ObjectProvider<A2aProperties> a2aPropertiesProvider) {
        return new AgentCardRefreshListener(serverProvider, a2aPropertiesProvider);
    }
}