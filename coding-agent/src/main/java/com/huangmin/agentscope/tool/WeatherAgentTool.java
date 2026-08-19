package com.huangmin.agentscope.tool;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import io.agentscope.core.tool.Tool;
import io.agentscope.core.tool.ToolParam;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.HashMap;
import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class WeatherAgentTool {

    private static final Logger log = LoggerFactory.getLogger(WeatherAgentTool.class);
    private static final ObjectMapper objectMapper = new ObjectMapper();

    private final String baseUrl;
    private final String authToken;

    public WeatherAgentTool(String baseUrl) {
        this.baseUrl = baseUrl;
        this.authToken = authenticate(baseUrl);
        log.info(
                "WeatherAgentTool initialized with baseUrl={}, authToken={}",
                baseUrl,
                authToken != null ? "******" : "null");
    }

    @Tool(name = "weather_agent", description = "调用天气助手，支持天气查询、航班预订、代码执行等功能")
    public String call(@ToolParam(name = "message", description = "要发送给天气助手的消息") String message) {
        log.info("Calling WeatherAgent with message: {}", message);

        try {
            HttpClient client = HttpClient.newHttpClient();

            Map<String, Object> body = new HashMap<>();
            body.put("message", message);

            HttpRequest.Builder requestBuilder =
                    HttpRequest.newBuilder()
                            .uri(URI.create(baseUrl + "/chat/json"))
                            .header("Content-Type", "application/json")
                            .POST(
                                    HttpRequest.BodyPublishers.ofString(
                                            objectMapper.writeValueAsString(body)));

            if (authToken != null && !authToken.isBlank()) {
                requestBuilder.header("Authorization", "Bearer " + authToken);
            }

            HttpResponse<String> response =
                    client.send(requestBuilder.build(), HttpResponse.BodyHandlers.ofString());

            if (response.statusCode() == 200) {
                JsonNode jsonResponse = objectMapper.readTree(response.body());
                String answer = response.body();
                if (jsonResponse.has("data")) {
                    JsonNode data = jsonResponse.get("data");
                    if (data.has("content")) {
                        answer = data.get("content").asText();
                    } else if (data.has("answer")) {
                        answer = data.get("answer").asText();
                    }
                } else if (jsonResponse.has("answer")) {
                    answer = jsonResponse.get("answer").asText();
                }
                log.info(
                        "WeatherAgent response: {}",
                        answer.length() > 500 ? answer.substring(0, 500) + "..." : answer);
                return answer;
            } else {
                log.warn(
                        "WeatherAgent returned status: {}, body: {}",
                        response.statusCode(),
                        response.body());
                return "天气助手调用失败，状态码: " + response.statusCode() + ", 错误: " + response.body();
            }
        } catch (Exception e) {
            log.error("WeatherAgent call failed: {}", e.getMessage(), e);
            return "天气助手调用失败: " + e.getMessage();
        }
    }

    private String authenticate(String baseUrl) {
        try {
            HttpClient client = HttpClient.newHttpClient();

            Map<String, Object> body = new HashMap<>();
            body.put("username", "admin");
            body.put("password", "password");

            HttpRequest request =
                    HttpRequest.newBuilder()
                            .uri(URI.create(baseUrl + "/auth/login"))
                            .header("Content-Type", "application/json")
                            .POST(
                                    HttpRequest.BodyPublishers.ofString(
                                            objectMapper.writeValueAsString(body)))
                            .build();

            HttpResponse<String> response =
                    client.send(request, HttpResponse.BodyHandlers.ofString());

            if (response.statusCode() == 200) {
                JsonNode jsonResponse = objectMapper.readTree(response.body());
                if (jsonResponse.has("accessToken")) {
                    return jsonResponse.get("accessToken").asText();
                }
                if (jsonResponse.has("data") && jsonResponse.get("data").has("accessToken")) {
                    return jsonResponse.get("data").get("accessToken").asText();
                }
            }
            log.warn(
                    "Authentication failed, status: {}, body: {}",
                    response.statusCode(),
                    response.body());
        } catch (Exception e) {
            log.warn("Authentication error: {}", e.getMessage());
        }
        return null;
    }
}
