package com.huangmin.agentscope.nacos.a2a.a2a;

import com.huangmin.agentscope.nacos.a2a.config.properties.A2aProperties;
import io.agentscope.core.a2a.server.executor.runner.AgentRequestOptions;
import io.agentscope.core.a2a.server.executor.runner.AgentRunner;
import io.agentscope.core.agent.Event;
import io.agentscope.core.agent.RuntimeContext;
import io.agentscope.core.agent.StreamOptions;
import io.agentscope.core.message.Msg;
import io.agentscope.harness.agent.HarnessAgent;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Flux;

@Component
public class A2aAgentRunner implements AgentRunner {

    private static final Logger log = LoggerFactory.getLogger(A2aAgentRunner.class);

    private final ObjectProvider<HarnessAgent> routerAgentProvider;
    private final A2aProperties a2aProperties;

    private final AtomicInteger activeRequests = new AtomicInteger(0);

    public A2aAgentRunner(
            ObjectProvider<HarnessAgent> routerAgentProvider,
            A2aProperties a2aProperties) {
        this.routerAgentProvider = routerAgentProvider;
        this.a2aProperties = a2aProperties;

        log.info("A2aAgentRunner 初始化完成, agentName={}", a2aProperties.getName());
    }

    @Override
    public String getAgentName() {
        return a2aProperties.getName();
    }

    @Override
    public String getAgentDescription() {
        return a2aProperties.getDescription();
    }

    public int getActiveRequestCount() {
        return activeRequests.get();
    }

    public HarnessAgent createRouterAgent() {
        return routerAgentProvider.getIfAvailable();
    }

    @Override
    public Flux<Event> stream(List<Msg> requestMessages, AgentRequestOptions options) {
        String taskId = options.getTaskId();
        int currentActive = activeRequests.incrementAndGet();

        HarnessAgent routerAgent = routerAgentProvider.getIfAvailable();
        if (routerAgent == null) {
            log.error("HarnessAgent 不可用, taskId={}", taskId);
            activeRequests.decrementAndGet();
            return Flux.error(new IllegalStateException("HarnessAgent 未初始化完成"));
        }
        RuntimeContext ctx =
                RuntimeContext.builder()
                        .sessionId(options.getSessionId())
                        .userId(options.getUserId())
                        .build();
        log.info("使用 HarnessAgent 处理请求, taskId={}, activeRequests={}, agentscope={}",
                taskId, currentActive, routerAgent);

        return routerAgent.stream(requestMessages, StreamOptions.defaults(), ctx)
                .doFinally(
                        signal -> {
                            int remainingActive = activeRequests.decrementAndGet();
                            log.info(
                                    "请求处理完成, taskId={}, signal={}, activeRequests={}",
                                    taskId,
                                    signal,
                                    remainingActive);
                        });
    }

    @Override
    public void stop(String taskId) {
        activeRequests.decrementAndGet();
        log.info("中断 HarnessAgent 请求, taskId={}", taskId);
        HarnessAgent routerAgent = routerAgentProvider.getIfAvailable();
        if (routerAgent != null) {
            routerAgent.interrupt();
        }
    }
}