package com.huangmin.agentscope.service;

import com.huangmin.agentscope.service.VectorSearchService.SearchResult;
import java.util.List;
import java.util.stream.Collectors;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

@Service
public class RerankService {

    private static final Logger logger = LoggerFactory.getLogger(RerankService.class);

    private final CrossEncoderRerankService crossEncoderRerankService;

    @Value("${rerank.enabled:true}")
    private boolean rerankEnabled;

    @Value("${rerank.top-n:10}")
    private int topN;

    @Value("${rerank.max-chunks:5}")
    private int maxChunks;

    public RerankService(CrossEncoderRerankService crossEncoderRerankService) {
        this.crossEncoderRerankService = crossEncoderRerankService;
    }

    public List<SearchResult> rerank(String query, List<SearchResult> results) {
        if (!rerankEnabled || results == null || results.isEmpty()) {
            return results;
        }

        logger.debug("Reranking {} results for query: {}", results.size(), query);

        List<SearchResult> topResults = results.stream().limit(topN).collect(Collectors.toList());

        List<SearchResult> crossEncoded = crossEncoderRerankService.rerank(query, topResults);

        List<SearchResult> finalResults =
                crossEncoded.stream().limit(maxChunks).collect(Collectors.toList());

        logger.debug("Reranking completed, returned {} results", finalResults.size());
        return finalResults;
    }
}
