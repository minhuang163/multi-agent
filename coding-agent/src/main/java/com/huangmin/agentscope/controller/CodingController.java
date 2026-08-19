package com.huangmin.agentscope.controller;

import com.huangmin.agentscope.dto.ChatRequest;
import com.huangmin.agentscope.dto.ChatResponse;
import com.huangmin.agentscope.dto.PendingToolCallDTO;
import com.huangmin.agentscope.service.AgentChatService;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/chat")
public class CodingController {

    private final AgentChatService agentChatService;

    public CodingController(AgentChatService agentChatService) {
        this.agentChatService = agentChatService;
    }

    @PostMapping
    public ResponseEntity<ChatResponse> ask(@Valid @RequestBody ChatRequest request) {
        ChatResponse response = agentChatService.ask(request);
        return ResponseEntity.ok(response);
    }

    @GetMapping("/pending/{sessionId}")
    public ResponseEntity<List<PendingToolCallDTO>> getPendingConfirmations(@PathVariable String sessionId) {
        List<PendingToolCallDTO> pending = agentChatService.getPendingConfirmations(sessionId);
        return ResponseEntity.ok(pending);
    }

    @PostMapping("/confirm")
    public ResponseEntity<ChatResponse> confirm(@RequestBody ChatRequest request) {
        ChatResponse response = agentChatService.ask(request);
        return ResponseEntity.ok(response);
    }

    @DeleteMapping("/pending/{sessionId}")
    public ResponseEntity<Void> clearPendingConfirmations(@PathVariable String sessionId) {
        agentChatService.clearPendingConfirmations(sessionId);
        return ResponseEntity.ok().build();
    }
}
