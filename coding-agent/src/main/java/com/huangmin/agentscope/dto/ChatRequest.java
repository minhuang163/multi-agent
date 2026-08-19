package com.huangmin.agentscope.dto;

import jakarta.validation.constraints.NotBlank;
import java.util.List;

public class ChatRequest {

    @NotBlank(message = "问题不能为空")
    private String question;

    @NotBlank(message = "用户ID不能为空")
    private String userId;

    @NotBlank(message = "会话ID不能为空")
    private String sessionId;

    private List<ConfirmResultDTO> confirmResults;

    public String getQuestion() {
        return question;
    }

    public void setQuestion(String question) {
        this.question = question;
    }

    public String getUserId() {
        return userId;
    }

    public void setUserId(String userId) {
        this.userId = userId;
    }

    public String getSessionId() {
        return sessionId;
    }

    public void setSessionId(String sessionId) {
        this.sessionId = sessionId;
    }

    public List<ConfirmResultDTO> getConfirmResults() {
        return confirmResults;
    }

    public void setConfirmResults(List<ConfirmResultDTO> confirmResults) {
        this.confirmResults = confirmResults;
    }
}
