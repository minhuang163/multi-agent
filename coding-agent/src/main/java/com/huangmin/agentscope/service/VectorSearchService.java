package com.huangmin.agentscope.service;

import co.elastic.clients.elasticsearch.ElasticsearchClient;
import co.elastic.clients.elasticsearch.core.IndexRequest;
import co.elastic.clients.elasticsearch.core.SearchRequest;
import co.elastic.clients.elasticsearch.core.SearchResponse;
import co.elastic.clients.elasticsearch.core.search.Hit;
import co.elastic.clients.elasticsearch.indices.CreateIndexRequest;
import co.elastic.clients.elasticsearch.indices.DeleteIndexRequest;
import co.elastic.clients.elasticsearch.indices.ExistsRequest;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.annotation.PostConstruct;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

@Service
public class VectorSearchService {

    private static final Logger logger = LoggerFactory.getLogger(VectorSearchService.class);
    private static final ObjectMapper objectMapper = new ObjectMapper();

    private final ElasticsearchClient elasticsearchClient;
    private final VectorEmbeddingService embeddingService;

    @Value("${elasticsearch.index-name:eqa_knowledge}")
    private String indexName;

    @Value("${embedding.dimension:384}")
    private int dimension;

    @Value("${hybrid.rrf-k:60}")
    private int rrfK;

    private boolean esAvailable = true;

    public VectorSearchService(
            ElasticsearchClient elasticsearchClient, VectorEmbeddingService embeddingService) {
        this.elasticsearchClient = elasticsearchClient;
        this.embeddingService = embeddingService;
    }

    @PostConstruct
    public void init() {
        try {
            if (elasticsearchClient != null) {
                if (!indexExists()) {
                    createIndex();
                    logger.info("Created Elasticsearch index: {}", indexName);
                } else {
                    logger.info("Elasticsearch index already exists: {}", indexName);
                }
                esAvailable = true;
                logger.info("Elasticsearch connection established successfully");
            } else {
                logger.warn("Elasticsearch client is null, vector search disabled");
            }
        } catch (IOException e) {
            logger.warn(
                    "Failed to initialize Elasticsearch index: {}. Vector search will be disabled.",
                    e.getMessage());
            esAvailable = false;
        }
    }

    public boolean isEsAvailable() {
        return esAvailable;
    }

    public boolean indexExists() throws IOException {
        return elasticsearchClient
                .indices()
                .exists(new ExistsRequest.Builder().index(indexName).build())
                .value();
    }

    public void createIndex() throws IOException {
        String mapping =
                String.format(
                        "{\n"
                                + "  \"mappings\": {\n"
                                + "    \"properties\": {\n"
                                + "      \"content\": {\n"
                                + "        \"type\": \"text\",\n"
                                + "        \"analyzer\": \"ik_max_word\",\n"
                                + "        \"search_analyzer\": \"ik_smart\"\n"
                                + "      },\n"
                                + "      \"title\": {\n"
                                + "        \"type\": \"text\",\n"
                                + "        \"analyzer\": \"ik_max_word\",\n"
                                + "        \"search_analyzer\": \"ik_smart\"\n"
                                + "      },\n"
                                + "      \"filename\": {\n"
                                + "        \"type\": \"keyword\"\n"
                                + "      },\n"
                                + "      \"chunkIndex\": {\n"
                                + "        \"type\": \"integer\"\n"
                                + "      },\n"
                                + "      \"vector\": {\n"
                                + "        \"type\": \"dense_vector\",\n"
                                + "        \"dims\": %d,\n"
                                + "        \"index\": true,\n"
                                + "        \"similarity\": \"cosine\"\n"
                                + "      }\n"
                                + "    }\n"
                                + "  }\n"
                                + "}",
                        dimension);

        CreateIndexRequest request =
                new CreateIndexRequest.Builder()
                        .index(indexName)
                        .withJson(new java.io.StringReader(mapping))
                        .build();

        elasticsearchClient.indices().create(request);
    }

    public void deleteIndex() throws IOException {
        elasticsearchClient
                .indices()
                .delete(new DeleteIndexRequest.Builder().index(indexName).build());
    }

    public void addDocument(String content, String title, String filename, int chunkIndex) {
        try {
            List<Double> vector = embeddingService.embed(content);
            
            if (vector == null) {
                logger.warn("Skipping document chunk: {} - chunk {} (embedding service unavailable)", filename, chunkIndex);
                return;
            }

            Map<String, Object> document = new HashMap<>();
            document.put("content", content);
            document.put("title", title);
            document.put("filename", filename);
            document.put("chunkIndex", chunkIndex);
            document.put("vector", vector);

            String id = UUID.randomUUID().toString();

            IndexRequest.Builder<Map<String, Object>> requestBuilder = new IndexRequest.Builder<>();
            requestBuilder.index(indexName);
            requestBuilder.id(id);
            requestBuilder.document(document);

            elasticsearchClient.index(requestBuilder.build());

            logger.debug("Added document chunk: {} - chunk {}", filename, chunkIndex);
        } catch (IOException e) {
            logger.error("Failed to add document to Elasticsearch", e);
        }
    }

    public void addDocuments(List<DocumentChunk> chunks) {
        for (DocumentChunk chunk : chunks) {
            addDocument(
                    chunk.getContent(),
                    chunk.getTitle(),
                    chunk.getFilename(),
                    chunk.getChunkIndex());
        }
    }

    public List<SearchResult> searchByVector(String query, int topK) {
        if (!esAvailable) {
            logger.warn("Vector search skipped - Elasticsearch not available");
            return Collections.emptyList();
        }
        try {
            List<Double> queryVector = embeddingService.embed(query);

            String jsonQuery =
                    String.format(
                            "{\"query\":{\"script_score\":{\"query\":{\"match_all\":{}},\"script\":{\"source\":\"cosineSimilarity(params.queryVector,"
                                + " 'vector') +"
                                + " 1.0\",\"params\":{\"queryVector\":%s}}}},\"size\":%d,\"sort\":[{\"_score\":\"desc\"}]}",
                            objectMapper.writeValueAsString(queryVector), topK);

            SearchRequest request =
                    SearchRequest.of(
                            s -> s.index(indexName).withJson(new java.io.StringReader(jsonQuery)));

            @SuppressWarnings("unchecked")
            SearchResponse<Map<String, Object>> response =
                    (SearchResponse<Map<String, Object>>)
                            (Object) elasticsearchClient.search(request, Map.class);
            List<SearchResult> results = convertHitsToResults(response.hits().hits());

            for (int i = 0; i < results.size(); i++) {
                results.get(i).setRank(i + 1);
                results.get(i).setScoreType("vector");
            }

            return results;

        } catch (Exception e) {
            logger.error("Vector search failed", e);
            return Collections.emptyList();
        }
    }

    public List<SearchResult> searchByBM25(String query, int topK) {
        if (!esAvailable) {
            logger.warn("BM25 search skipped - Elasticsearch not available");
            return Collections.emptyList();
        }
        try {
            SearchRequest.Builder requestBuilder = new SearchRequest.Builder();
            requestBuilder.index(indexName);
            requestBuilder.size(topK);

            requestBuilder.query(
                    q ->
                            q.bool(
                                    b ->
                                            b.should(
                                                            s2 ->
                                                                    s2.match(
                                                                            m ->
                                                                                    m.field(
                                                                                                    "content")
                                                                                            .query(
                                                                                                    query)
                                                                                            .boost(
                                                                                                    0.7f)))
                                                    .should(
                                                            s2 ->
                                                                    s2.match(
                                                                            m ->
                                                                                    m.field("title")
                                                                                            .query(
                                                                                                    query)
                                                                                            .boost(
                                                                                                    1.3f)))));

            requestBuilder.sort(
                    sort ->
                            sort.field(
                                    f ->
                                            f.field("_score")
                                                    .order(
                                                            co.elastic.clients.elasticsearch._types
                                                                    .SortOrder.Desc)));

            @SuppressWarnings("unchecked")
            SearchResponse<Map<String, Object>> response =
                    (SearchResponse<Map<String, Object>>)
                            (Object) elasticsearchClient.search(requestBuilder.build(), Map.class);
            List<SearchResult> results = convertHitsToResults(response.hits().hits());

            for (int i = 0; i < results.size(); i++) {
                results.get(i).setRank(i + 1);
                results.get(i).setScoreType("bm25");
            }

            return results;

        } catch (Exception e) {
            logger.error("BM25 search failed", e);
            return Collections.emptyList();
        }
    }

    public List<SearchResult> searchHybrid(String query, int topK) {
        List<SearchResult> vectorResults = searchByVector(query, topK);
        List<SearchResult> bm25Results = searchByBM25(query, topK);

        return fuseWithRRF(vectorResults, bm25Results, topK);
    }

    public List<SearchResult> fuseWithRRF(
            List<SearchResult> vectorResults, List<SearchResult> bm25Results, int topK) {
        Map<String, SearchResult> mergedMap = new LinkedHashMap<>();

        for (SearchResult result : vectorResults) {
            String key = result.getFilename() + "_" + result.getChunkIndex();
            mergedMap.put(key, result);
        }

        for (SearchResult result : bm25Results) {
            String key = result.getFilename() + "_" + result.getChunkIndex();
            if (mergedMap.containsKey(key)) {
                SearchResult existing = mergedMap.get(key);
                existing.setBm25Score(result.getScore());
                existing.setBm25Rank(result.getRank());
            } else {
                result.setVectorScore(0.0);
                result.setVectorRank(vectorResults.size() + 1);
                mergedMap.put(key, result);
            }
        }

        for (SearchResult result : mergedMap.values()) {
            double rrfScore = calculateRRFScore(result.getVectorRank(), result.getBm25Rank());
            result.setScore(rrfScore);
        }

        List<SearchResult> finalResults =
                mergedMap.values().stream()
                        .sorted(Comparator.comparingDouble(SearchResult::getScore).reversed())
                        .limit(topK)
                        .collect(Collectors.toList());

        logger.info(
                "RRF fusion completed: {} vector results + {} BM25 results = {} fused results",
                vectorResults.size(),
                bm25Results.size(),
                finalResults.size());

        return finalResults;
    }

    private double calculateRRFScore(int vectorRank, int bm25Rank) {
        double vectorScore = vectorRank > 0 ? 1.0 / (rrfK + vectorRank) : 0.0;
        double bm25Score = bm25Rank > 0 ? 1.0 / (rrfK + bm25Rank) : 0.0;
        return vectorScore + bm25Score;
    }

    private List<SearchResult> convertHitsToResults(List<Hit<Map<String, Object>>> hits) {
        List<SearchResult> results = new ArrayList<>();
        for (Hit<Map<String, Object>> hit : hits) {
            Map<String, Object> source = hit.source();
            if (source != null) {
                SearchResult result = new SearchResult();
                result.setContent((String) source.get("content"));
                result.setTitle((String) source.get("title"));
                result.setFilename((String) source.get("filename"));
                result.setChunkIndex(((Number) source.get("chunkIndex")).intValue());
                result.setScore(hit.score() != null ? hit.score().doubleValue() : 0.0);
                result.setVectorScore(result.getScore());
                result.setBm25Score(result.getScore());
                results.add(result);
            }
        }
        return results;
    }

    public long getDocumentCount() {
        try {
            @SuppressWarnings("unchecked")
            SearchResponse<Map<String, Object>> response =
                    (SearchResponse<Map<String, Object>>)
                            (Object)
                                    elasticsearchClient.search(
                                            s -> s.index(indexName).size(0), Map.class);
            return response.hits().total().value();
        } catch (Exception e) {
            logger.error("Failed to get document count", e);
            return 0;
        }
    }

    public static class DocumentChunk {
        private String content;
        private String title;
        private String filename;
        private int chunkIndex;

        public DocumentChunk(String content, String title, String filename, int chunkIndex) {
            this.content = content;
            this.title = title;
            this.filename = filename;
            this.chunkIndex = chunkIndex;
        }

        public String getContent() {
            return content;
        }

        public String getTitle() {
            return title;
        }

        public String getFilename() {
            return filename;
        }

        public int getChunkIndex() {
            return chunkIndex;
        }
    }

    public static class SearchResult {
        private String content;
        private String title;
        private String filename;
        private int chunkIndex;
        private double score;
        private int rank;
        private String scoreType;

        private double vectorScore;
        private int vectorRank;
        private double bm25Score;
        private int bm25Rank;

        public String getContent() {
            return content;
        }

        public void setContent(String content) {
            this.content = content;
        }

        public String getTitle() {
            return title;
        }

        public void setTitle(String title) {
            this.title = title;
        }

        public String getFilename() {
            return filename;
        }

        public void setFilename(String filename) {
            this.filename = filename;
        }

        public int getChunkIndex() {
            return chunkIndex;
        }

        public void setChunkIndex(int chunkIndex) {
            this.chunkIndex = chunkIndex;
        }

        public double getScore() {
            return score;
        }

        public void setScore(double score) {
            this.score = score;
        }

        public int getRank() {
            return rank;
        }

        public void setRank(int rank) {
            this.rank = rank;
        }

        public String getScoreType() {
            return scoreType;
        }

        public void setScoreType(String scoreType) {
            this.scoreType = scoreType;
        }

        public double getVectorScore() {
            return vectorScore;
        }

        public void setVectorScore(double vectorScore) {
            this.vectorScore = vectorScore;
        }

        public int getVectorRank() {
            return vectorRank;
        }

        public void setVectorRank(int vectorRank) {
            this.vectorRank = vectorRank;
        }

        public double getBm25Score() {
            return bm25Score;
        }

        public void setBm25Score(double bm25Score) {
            this.bm25Score = bm25Score;
        }

        public int getBm25Rank() {
            return bm25Rank;
        }

        public void setBm25Rank(int bm25Rank) {
            this.bm25Rank = bm25Rank;
        }
    }
}
