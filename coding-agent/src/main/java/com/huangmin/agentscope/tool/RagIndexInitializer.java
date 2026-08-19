package com.huangmin.agentscope.tool;

import com.huangmin.agentscope.config.IndexConfig;
import com.huangmin.agentscope.service.DocumentChunkService;
import com.huangmin.agentscope.service.VectorSearchService;
import jakarta.annotation.PostConstruct;
import java.io.File;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

@Component
public class RagIndexInitializer {

    private static final Logger logger = LoggerFactory.getLogger(RagIndexInitializer.class);

    private final IndexConfig indexConfig;
    private final DocumentChunkService documentChunkService;
    private final VectorSearchService vectorSearchService;

    public RagIndexInitializer(IndexConfig indexConfig, DocumentChunkService documentChunkService, VectorSearchService vectorSearchService) {
        this.indexConfig = indexConfig;
        this.documentChunkService = documentChunkService;
        this.vectorSearchService = vectorSearchService;
    }

    @PostConstruct
    public void init() {
        logger.info("正在初始化 RAG 文档索引...");
        logger.info("文档目录: {}", indexConfig.getDocDir());
        logger.info("索引路径: {}", indexConfig.getIndexPath());
        logger.info("支持的文件类型: {}", indexConfig.getSupportedExtensions());
        
        IndexBuilder builder = new IndexBuilder(indexConfig);
        try {
            builder.buildFullIndex();
            logger.info("Lucene索引构建完成");
        } catch (Exception e) {
            logger.error("Lucene索引构建失败: {}", e.getMessage(), e);
        }
        
        try {
            indexExistingDocsToElasticsearch();
        } catch (Exception e) {
            logger.error("Elasticsearch索引构建失败: {}", e.getMessage(), e);
        }
    }

    private void indexExistingDocsToElasticsearch() {
        if (!vectorSearchService.isEsAvailable()) {
            logger.warn("Elasticsearch不可用，跳过文档向量化索引");
            return;
        }

        File docsDir = new File(indexConfig.getDocDir());
        if (!docsDir.exists() || !docsDir.isDirectory()) {
            logger.info("文档目录不存在: {}", docsDir.getAbsolutePath());
            return;
        }

        File[] files = docsDir.listFiles((dir, name) -> {
            String lowerName = name.toLowerCase();
            List<String> supportedExts = indexConfig.getSupportedExtensions();
            return supportedExts.stream().anyMatch(lowerName::endsWith);
        });

        if (files == null || files.length == 0) {
            logger.info("文档目录中没有支持的文件");
            return;
        }

        logger.info("发现 {} 个文档文件，开始向量化索引...", files.length);
        int indexedCount = 0;

        for (File file : files) {
            try {
                documentChunkService.processAndIndexFile(file);
                indexedCount++;
                logger.info("文档向量化成功: {}", file.getName());
            } catch (Exception e) {
                logger.error("文档向量化失败: {}, 错误: {}", file.getName(), e.getMessage());
            }
        }

        logger.info("向量化索引完成，共索引 {} 个文档", indexedCount);
    }
}