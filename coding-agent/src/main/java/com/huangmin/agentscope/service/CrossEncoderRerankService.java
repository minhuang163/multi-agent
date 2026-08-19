package com.huangmin.agentscope.service;

import com.huangmin.agentscope.service.VectorSearchService.SearchResult;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

@Service
public class CrossEncoderRerankService {

    private static final Logger logger = LoggerFactory.getLogger(CrossEncoderRerankService.class);

    @Value("${cross-encoder.enabled:true}")
    private boolean enabled;

    @Value("${cross-encoder.top-n:10}")
    private int topN;

    @Value("${cross-encoder.max-chunks:5}")
    private int maxChunks;

    public List<SearchResult> rerank(String query, List<SearchResult> results) {
        if (!enabled || results == null || results.isEmpty()) {
            return results;
        }

        logger.debug("Cross-Encoder reranking {} results for query: {}", results.size(), query);

        List<SearchResult> topResults = results.stream().limit(topN).collect(Collectors.toList());

        List<RerankedResult> reranked = new ArrayList<>();
        for (SearchResult result : topResults) {
            double score = computeCrossEncoderScore(query, result);
            reranked.add(new RerankedResult(result, score));
        }

        reranked.sort(Comparator.comparingDouble(RerankedResult::getScore).reversed());

        List<SearchResult> finalResults =
                reranked.stream()
                        .limit(maxChunks)
                        .map(RerankedResult::getResult)
                        .collect(Collectors.toList());

        logger.debug("Cross-Encoder reranking completed, returned {} results", finalResults.size());
        return finalResults;
    }

    private double computeCrossEncoderScore(String query, SearchResult result) {
        String content = result.getContent();
        if (content == null || content.isEmpty()) {
            return 0.0;
        }

        double score = 0.0;

        String lowerQuery = query.toLowerCase();
        String lowerContent = content.toLowerCase();

        String[] queryTokens = lowerQuery.split("[\\s,，。！？、;；]+");
        Set<String> queryTokenSet = new HashSet<>();
        for (String token : queryTokens) {
            if (token.length() > 1) {
                queryTokenSet.add(token);
            }
        }

        int matchedTokens = 0;
        int totalQueryTokens = queryTokenSet.size();

        if (totalQueryTokens > 0) {
            for (String token : queryTokenSet) {
                if (lowerContent.contains(token)) {
                    matchedTokens++;
                }
            }
            score += (double) matchedTokens / totalQueryTokens * 0.4;
        }

        int queryLength = lowerQuery.length();
        int contentLength = lowerContent.length();

        int firstOccurrence = lowerContent.indexOf(lowerQuery);
        if (firstOccurrence >= 0) {
            double positionScore = Math.max(0, 1.0 - (double) firstOccurrence / contentLength);
            score += positionScore * 0.2;
        }

        int contentMatches = countMatches(lowerContent, lowerQuery);
        if (contentMatches > 0) {
            score += Math.min(1.0, contentMatches * 0.1);
        }

        String title = result.getTitle();
        if (title != null && !title.isEmpty()) {
            String lowerTitle = title.toLowerCase();
            int titleMatches = countMatches(lowerTitle, lowerQuery);
            if (titleMatches > 0) {
                score += Math.min(0.3, titleMatches * 0.15);
            }
        }

        double originalScore = result.getScore();
        double normalizedOriginalScore =
                originalScore > 0 ? Math.min(1.0, originalScore / 2.0) : 0.0;
        score += normalizedOriginalScore * 0.3;

        return Math.min(1.0, Math.max(0, score));
    }

    private int countMatches(String text, String query) {
        int count = 0;
        int index = 0;
        while ((index = text.indexOf(query, index)) != -1) {
            count++;
            index += query.length();
        }
        return count;
    }

    private static class RerankedResult {
        private final SearchResult result;
        private final double score;

        public RerankedResult(SearchResult result, double score) {
            this.result = result;
            this.score = score;
        }

        public SearchResult getResult() {
            return result;
        }

        public double getScore() {
            return score;
        }
    }
}
