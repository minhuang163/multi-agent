package com.huangmin.agentscope.tool;

import io.agentscope.core.tool.Tool;
import io.agentscope.core.tool.ToolParam;
import com.huangmin.agentscope.config.IndexConfig;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import org.apache.lucene.analysis.standard.StandardAnalyzer;
import org.apache.lucene.document.Document;
import org.apache.lucene.index.DirectoryReader;
import org.apache.lucene.queryparser.classic.QueryParser;
import org.apache.lucene.search.IndexSearcher;
import org.apache.lucene.search.TopDocs;
import org.apache.lucene.store.FSDirectory;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

@Component
public class LuceneSearchTool {

    private static final Logger logger = LoggerFactory.getLogger(LuceneSearchTool.class);

    private final IndexConfig indexConfig;
    private final StandardAnalyzer analyzer = new StandardAnalyzer();

    public LuceneSearchTool(IndexConfig indexConfig) {
        this.indexConfig = indexConfig;
    }

    public void buildIndex() throws Exception {
        IndexBuilder builder = new IndexBuilder(indexConfig);
        builder.buildFullIndex();
    }

    @Tool(name = "searchFiles", description = "在大规模文档库中通过关键词快速检索相关文件路径")
    @SuppressWarnings("deprecation")
    public String searchFiles(@ToolParam(name = "keyword", description = "搜索关键词") String keyword)
            throws Exception {
        Path indexDir = Paths.get(indexConfig.getIndexPath());
        
        if (!Files.exists(indexDir)) {
            logger.warn("Index directory does not exist: {}", indexDir.toAbsolutePath());
            logger.warn("Building index first...");
            buildIndex();
        }

        try (DirectoryReader reader = DirectoryReader.open(FSDirectory.open(indexDir))) {
            logger.info("Searching for keyword: {}", keyword);
            IndexSearcher searcher = new IndexSearcher(reader);
            QueryParser parser = new QueryParser("content", analyzer);
            TopDocs results = searcher.search(parser.parse(keyword), 10);

            if (results.scoreDocs.length == 0) {
                return "[]";
            }
            
            StringBuilder sb = new StringBuilder("[");
            for (int i = 0; i < results.scoreDocs.length; i++) {
                Document doc = searcher.doc(results.scoreDocs[i].doc);
                String path = doc.get("path");
                if (i > 0) {
                    sb.append(", ");
                }
                sb.append("\"").append(path).append("\"");
            }
            sb.append("]");
            
            String result = sb.toString();
            logger.info("Found {} results for keyword: {}, result: {}", results.scoreDocs.length, keyword, result);
            return result;
        }
    }
}