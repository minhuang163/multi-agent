package com.huangmin.agentscope.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.ArrayList;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

@Service
public class VectorEmbeddingService {

    private static final Logger logger = LoggerFactory.getLogger(VectorEmbeddingService.class);

    @Value("${embedding.base-url:http://localhost:11434/v1}")
    private String baseUrl;

    @Value("${embedding.model:bge-small-q8-zh}")
    private String modelName;

    @Value("${embedding.dimension:384}")
    private int dimension;

    private final HttpClient httpClient = HttpClient.newHttpClient();
    private final ObjectMapper objectMapper = new ObjectMapper();

    public List<Double> embed(String text) {
        try {
            String url = baseUrl + "/embeddings";

            String requestBody =
                    String.format(
                            "{\"model\": \"%s\", \"input\": \"%s\"}", modelName, escapeJson(text));

            HttpRequest request =
                    HttpRequest.newBuilder()
                            .uri(URI.create(url))
                            .header("Content-Type", "application/json")
                            .POST(HttpRequest.BodyPublishers.ofString(requestBody))
                            .build();

            HttpResponse<String> response =
                    httpClient.send(request, HttpResponse.BodyHandlers.ofString());

            if (response.statusCode() != 200) {
                logger.error("Embedding request failed: {}", response.body());
                return null;
            }

            JsonNode root = objectMapper.readTree(response.body());
            JsonNode embeddingNode = root.get("data").get(0).get("embedding");

            List<Double> embedding = new ArrayList<>();
            for (JsonNode node : embeddingNode) {
                embedding.add(node.asDouble());
            }

            logger.debug("Embedding generated: {} dimensions", embedding.size());
            return embedding;

        } catch (Exception e) {
            logger.error("Failed to generate embedding", e);
            return null;
        }
    }

    public List<List<Double>> batchEmbed(List<String> texts) {
        List<List<Double>> embeddings = new ArrayList<>();
        for (String text : texts) {
            embeddings.add(embed(text));
        }
        return embeddings;
    }

    private List<Double> createZeroVector() {
        List<Double> vector = new ArrayList<>();
        for (int i = 0; i < dimension; i++) {
            vector.add(0.0);
        }
        return vector;
    }

    private String escapeJson(String text) {
        return text.replace("\\", "\\\\")
                .replace("\"", "\\\"")
                .replace("\n", "\\n")
                .replace("\r", "\\r")
                .replace("\t", "\\t");
    }

    public int getDimension() {
        return dimension;
    }
}
