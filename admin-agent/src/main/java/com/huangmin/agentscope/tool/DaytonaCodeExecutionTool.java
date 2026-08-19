package com.huangmin.agentscope.tool;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import io.agentscope.core.tool.Tool;
import io.agentscope.core.tool.ToolParam;
import com.huangmin.agentscope.config.properties.DaytonaProperties;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.client.RestTemplate;

public class DaytonaCodeExecutionTool {

    private static final Logger log = LoggerFactory.getLogger(DaytonaCodeExecutionTool.class);

    private final RestTemplate restTemplate;
    private final String controlPlaneUrl;
    private final String apiKey;
    private final String snapshotId;
    private final ObjectMapper objectMapper = new ObjectMapper();

    public DaytonaCodeExecutionTool(DaytonaProperties properties) {
        this.controlPlaneUrl = properties.getControlPlaneUrl();
        this.apiKey = properties.getApiKey();
        this.snapshotId = properties.getSnapshotId();

        this.restTemplate = new RestTemplate();

        log.info(
                "DaytonaCodeExecutionTool 已初始化: controlPlaneUrl={}, snapshotId={}, apiKey={}",
                controlPlaneUrl,
                snapshotId,
                apiKey != null && !apiKey.isEmpty() ? "***" : "null/empty");
    }

    @Tool(
            name = "execute_code",
            description = "在安全沙箱中执行代码，支持 Python、JavaScript 等语言。用于计算、数据分析、逻辑处理等需要代码执行的场景。")
    public String executeCode(
            @ToolParam(name = "code", description = "要执行的代码") String code,
            @ToolParam(
                            name = "language",
                            description = "代码语言，可选值：python, javascript, java, go, shell。默认 python",
                            required = false)
                    String language) {

        if (language == null || language.isEmpty()) {
            language = "python";
        }

        log.info("执行代码: language={}, code={}", language, code);

        try {
            String sandboxId = createSandbox();
            if (sandboxId == null) {
                return """
                【代码执行失败】
                无法创建沙箱，请检查 Daytona 服务配置。
                """;
            }

            String result = runCode(sandboxId, code, language);

            deleteSandbox(sandboxId);

            return """
            【代码执行成功】
            语言：%s
            输出：%s
            """
                    .formatted(language, result);

        } catch (Exception e) {
            log.error("Daytona 代码执行失败", e);
            return """
            【代码执行异常】
            语言：%s
            错误：%s
            """
                    .formatted(language, e.getMessage());
        }
    }

    private String createSandbox() {
        try {
            ObjectNode body = objectMapper.createObjectNode();
            body.put("snapshot", snapshotId);

            HttpHeaders headers = new HttpHeaders();
            headers.setContentType(MediaType.APPLICATION_JSON);
            headers.set("Authorization", "Bearer " + apiKey);

            HttpEntity<String> entity = new HttpEntity<>(body.toString(), headers);

            ResponseEntity<String> response =
                    restTemplate.exchange(
                            controlPlaneUrl + "/sandbox", HttpMethod.POST, entity, String.class);

            JsonNode jsonNode = objectMapper.readTree(response.getBody());
            String sandboxId = jsonNode.get("id").asText();

            waitForSandboxStarted(sandboxId);

            return sandboxId;
        } catch (Exception e) {
            log.error("创建沙箱失败", e);
            return null;
        }
    }

    private void waitForSandboxStarted(String sandboxId) throws InterruptedException {
        int maxRetries = 20;
        int retryCount = 0;

        while (retryCount < maxRetries) {
            try {
                HttpHeaders headers = new HttpHeaders();
                headers.set("Authorization", "Bearer " + apiKey);
                HttpEntity<Void> entity = new HttpEntity<>(headers);

                ResponseEntity<String> response =
                        restTemplate.exchange(
                                controlPlaneUrl + "/sandbox/" + sandboxId,
                                HttpMethod.GET,
                                entity,
                                String.class);

                JsonNode jsonNode = objectMapper.readTree(response.getBody());
                String state = jsonNode.has("state") ? jsonNode.get("state").asText() : "";

                if ("started".equals(state)) {
                    log.debug("沙箱已启动: {}", sandboxId);
                    return;
                }

                log.debug("沙箱状态: {}, 等待中...", state);
            } catch (Exception e) {
                log.debug("检查沙箱状态失败: {}", e.getMessage());
            }

            retryCount++;
            Thread.sleep(500);
        }

        log.warn("沙箱启动超时: {}", sandboxId);
    }

    private String runCode(String sandboxId, String code, String language) {
        try {
            ObjectNode body = objectMapper.createObjectNode();
            body.put("code", code);
            body.put("language", language);

            HttpHeaders headers = new HttpHeaders();
            headers.setContentType(MediaType.APPLICATION_JSON);
            headers.set("Authorization", "Bearer " + apiKey);

            HttpEntity<String> entity = new HttpEntity<>(body.toString(), headers);

            String url = "https://proxy.app.daytona.io/toolbox/" + sandboxId + "/process/code-run";
            log.info("调用 Daytona Toolbox API: url={}, body={}", url, body.toString());

            ResponseEntity<String> response =
                    restTemplate.exchange(url, HttpMethod.POST, entity, String.class);

            JsonNode jsonNode = objectMapper.readTree(response.getBody());

            if (jsonNode.has("result")) {
                return jsonNode.get("result").asText();
            } else if (jsonNode.has("error")) {
                throw new RuntimeException(jsonNode.get("error").asText());
            }

            return response.getBody();
        } catch (Exception e) {
            log.error("执行代码失败", e);
            throw new RuntimeException("代码执行失败: " + e.getMessage());
        }
    }

    private void deleteSandbox(String sandboxId) {
        try {
            HttpHeaders headers = new HttpHeaders();
            headers.set("Authorization", "Bearer " + apiKey);

            HttpEntity<Void> entity = new HttpEntity<>(headers);

            restTemplate.exchange(
                    controlPlaneUrl + "/sandbox/" + sandboxId,
                    HttpMethod.DELETE,
                    entity,
                    Void.class);
            log.debug("沙箱已删除: {}", sandboxId);
        } catch (Exception e) {
            log.warn("删除沙箱失败", e);
        }
    }
}
