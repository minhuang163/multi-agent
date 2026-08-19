package com.huangmin.agentscope.tool;

import io.agentscope.core.tool.Tool;
import com.huangmin.agentscope.service.RerankService;
import com.huangmin.agentscope.service.VectorSearchService;
import com.huangmin.agentscope.service.VectorSearchService.SearchResult;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

@Component
public class VectorStoreTool {

    private static final Logger logger = LoggerFactory.getLogger(VectorStoreTool.class);

    private final VectorSearchService vectorSearchService;
    private final RerankService rerankService;

    public VectorStoreTool(VectorSearchService vectorSearchService, RerankService rerankService) {
        this.vectorSearchService = vectorSearchService;
        this.rerankService = rerankService;
    }

    @Tool(name = "vectorSearch", description = "向量检索：根据语义相似度搜索知识库，返回相关文档片段")
    public String vectorSearch(String query) {
        if (query == null || query.trim().isEmpty()) {
            return "错误：查询关键词不能为空";
        }
        return vectorSearchWithTopK(query, 10);
    }

    @Tool(name = "vectorSearchWithTopK", description = "向量检索：根据语义相似度搜索知识库，返回相关文档片段，参数：query, topK")
    public String vectorSearchWithTopK(String query, Integer topK) {
        if (query == null || query.trim().isEmpty()) {
            return "错误：查询关键词不能为空";
        }
        if (topK == null) {
            topK = 10;
        }
        logger.info("Vector search query: {}, topK: {}", query, topK);

        if (!vectorSearchService.isEsAvailable()) {
            return "向量检索不可用：Elasticsearch 未连接。请启动 Elasticsearch 服务后重试。";
        }

        try {
            List<SearchResult> results = vectorSearchService.searchHybrid(query, topK);

            if (results.isEmpty()) {
                return "未找到相关文档，请先上传文档到向量库";
            }

            List<SearchResult> reranked = rerankService.rerank(query, results);

            StringBuilder sb = new StringBuilder();
            sb.append("检索到 ").append(reranked.size()).append(" 条相关结果：\n\n");

            int index = 1;
            for (SearchResult result : reranked) {
                sb.append("【")
                        .append(index++)
                        .append("】")
                        .append(result.getFilename())
                        .append(" - ")
                        .append(result.getTitle())
                        .append("\n");
                sb.append("相似度：").append(String.format("%.4f", result.getScore())).append("\n");
                sb.append("内容：").append(truncateContent(result.getContent(), 300)).append("\n\n");
            }

            String result = sb.toString();
            logger.debug("Vector search result: {} chars", result.length());
            return result;

        } catch (Exception e) {
            logger.error("Vector search failed", e);
            return "检索失败：" + e.getMessage();
        }
    }

    @Tool(name = "getDocumentCount", description = "查询向量库中文档数量")
    public String getDocumentCount() {
        try {
            long count = vectorSearchService.getDocumentCount();
            return "向量库中共有 " + count + " 条文档片段";
        } catch (Exception e) {
            logger.error("Failed to get document count", e);
            return "查询失败：" + e.getMessage();
        }
    }

    @Tool(name = "checkVectorStore", description = "检查向量库是否可用")
    public String checkVectorStore() {
        if (!vectorSearchService.isEsAvailable()) {
            return "向量库状态：Elasticsearch 未连接，请先启动 Elasticsearch 服务";
        }
        try {
            boolean exists = vectorSearchService.indexExists();
            if (exists) {
                long count = vectorSearchService.getDocumentCount();
                return "向量库状态：正常，共 " + count + " 条文档片段";
            } else {
                return "向量库状态：索引不存在，已自动创建";
            }
        } catch (Exception e) {
            logger.error("Failed to check vector store", e);
            return "向量库状态：异常 - " + e.getMessage();
        }
    }

    private String truncateContent(String content, int maxLength) {
        if (content == null) {
            return "";
        }
        if (content.length() <= maxLength) {
            return content;
        }
        return content.substring(0, maxLength) + "...";
    }
}
