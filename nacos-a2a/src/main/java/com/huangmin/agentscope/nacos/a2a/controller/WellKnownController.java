package com.huangmin.agentscope.nacos.a2a.controller;

import io.a2a.spec.AgentCard;
import io.agentscope.core.a2a.server.AgentScopeA2aServer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.LinkedHashMap;
import java.util.Map;

@RestController
public class WellKnownController {

    private static final Logger log = LoggerFactory.getLogger(WellKnownController.class);

    private final ObjectProvider<AgentScopeA2aServer> serverProvider;

    public WellKnownController(ObjectProvider<AgentScopeA2aServer> serverProvider) {
        this.serverProvider = serverProvider;
    }

    @GetMapping(value = "/.well-known/agent-card.json", produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<Map<String, Object>> getAgentCard() {
        AgentScopeA2aServer server = serverProvider.getIfAvailable();
        if (server == null) {
            log.warn("AgentScopeA2aServer 不可用，无法返回 AgentCard");
            Map<String, Object> error = new LinkedHashMap<>();
            error.put("error", "AgentScopeA2aServer not available");
            return ResponseEntity.status(503).body(error);
        }

        AgentCard card = server.getAgentCard();
        if (card == null) {
            log.warn("AgentCard 为空");
            Map<String, Object> error = new LinkedHashMap<>();
            error.put("error", "AgentCard not found");
            return ResponseEntity.status(404).body(error);
        }

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("name", card.name());
        result.put("description", card.description());
        result.put("url", card.url());
        result.put("version", card.version());
        result.put("capabilities", card.capabilities());
        result.put("defaultInputModes", card.defaultInputModes());
        result.put("defaultOutputModes", card.defaultOutputModes());
        result.put("skills", card.skills());
        result.put("preferredTransport", card.preferredTransport());

        log.debug("返回 AgentCard: name={}", card.name());
        return ResponseEntity.ok(result);
    }
}