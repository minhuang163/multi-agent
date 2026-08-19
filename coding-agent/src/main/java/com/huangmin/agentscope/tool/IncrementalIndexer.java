package com.huangmin.agentscope.tool;

import com.huangmin.agentscope.config.IndexConfig;
import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.HashMap;
import java.util.Map;
import org.apache.lucene.analysis.standard.StandardAnalyzer;
import org.apache.lucene.document.Document;
import org.apache.lucene.document.Field;
import org.apache.lucene.document.LongPoint;
import org.apache.lucene.document.StoredField;
import org.apache.lucene.document.TextField;
import org.apache.lucene.index.DirectoryReader;
import org.apache.lucene.index.IndexWriter;
import org.apache.lucene.index.IndexWriterConfig;
import org.apache.lucene.index.LeafReaderContext;
import org.apache.lucene.index.Term;
import org.apache.lucene.store.FSDirectory;
import org.apache.pdfbox.Loader;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.text.PDFTextStripper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

@SuppressWarnings("deprecation")
public class IncrementalIndexer {
    private static final Logger logger = LoggerFactory.getLogger(IncrementalIndexer.class);

    private final StandardAnalyzer analyzer = new StandardAnalyzer();
    private final IndexConfig indexConfig;


    public IncrementalIndexer(IndexConfig config) {
        this.indexConfig = config;
    }


    public void updateIndex() throws IOException {
        IndexWriterConfig config = new IndexWriterConfig(analyzer);
        config.setOpenMode(IndexWriterConfig.OpenMode.CREATE_OR_APPEND);

        int addedCount = 0;
        int updatedCount = 0;
        int deletedCount = 0;

        try (IndexWriter writer = new IndexWriter(FSDirectory.open(Paths.get(indexConfig.getIndexPath())), config)) {
            Map<String, Long> indexedFiles = getIndexedFilePaths(writer);
            Map<String, Long> currentFiles = getCurrentFilePaths();

            for (Map.Entry<String, Long> entry : currentFiles.entrySet()) {
                String path = entry.getKey();
                long lastModified = entry.getValue();

                if (!indexedFiles.containsKey(path)) {
                    indexFile(writer, Paths.get(path), lastModified);
                    addedCount++;
                } else if (indexedFiles.get(path) < lastModified) {
                    writer.deleteDocuments(new Term("path", path));
                    indexFile(writer, Paths.get(path), lastModified);
                    updatedCount++;
                }
            }

            for (String path : indexedFiles.keySet()) {
                if (!currentFiles.containsKey(path)) {
                    writer.deleteDocuments(new Term("path", path));
                    deletedCount++;
                }
            }

            writer.commit();
        }

        logger.info("Incremental index update completed: added={}, updated={}, deleted={}", 
                addedCount, updatedCount, deletedCount);
    }

    private Map<String, Long> getIndexedFilePaths(IndexWriter writer) throws IOException {
        Map<String, Long> map = new HashMap<>();
        try (var reader = DirectoryReader.open(writer)) {
            for (LeafReaderContext leafCtx : reader.leaves()) {
                var leafReader = leafCtx.reader();
                int docBase = leafCtx.docBase;
                var liveDocs = leafReader.getLiveDocs();
                for (int i = 0; i < leafReader.maxDoc(); i++) {
                    if (liveDocs != null && !liveDocs.get(i)) continue;
                    Document doc = reader.document(docBase + i);
                    String path = doc.get("path");
                    long timestamp =
                            doc.getField("last_modified") != null
                                    ? ((Number) doc.getField("last_modified").numericValue())
                                            .longValue()
                                    : 0;
                    map.put(path, timestamp);
                }
            }
        }
        return map;
    }

    private Map<String, Long> getCurrentFilePaths() throws IOException {
        Map<String, Long> map = new HashMap<>();
        Files.walk(Paths.get(indexConfig.getDocDir()))
                .filter(Files::isRegularFile)
                .filter(path -> {
                    String lowerPath = path.toString().toLowerCase();
                    return indexConfig.getSupportedExtensions().stream().anyMatch(lowerPath::endsWith);
                })
                .forEach(path -> {
                    try {
                        map.put(path.toString(), Files.getLastModifiedTime(path).toMillis());
                    } catch (IOException e) {
                        logger.error("Failed to get last modified time for: {}", path, e);
                    }
                });
        return map;
    }

    private void indexFile(IndexWriter writer, Path file, long lastModified) throws IOException {
        try {
            Document doc = new Document();
            doc.add(new StoredField("path", file.toString()));
            doc.add(new StoredField("filename", file.getFileName().toString()));
            doc.add(new LongPoint("last_modified", lastModified));
            doc.add(new StoredField("last_modified", lastModified));

            String content = extractContent(file);
            if (content.isEmpty()) {
                logger.warn("Skipping empty content file: {}", file.getFileName());
                return;
            }

            doc.add(new TextField("content", content, Field.Store.NO));
            writer.addDocument(doc);
            logger.debug("Indexed file: {}", file.getFileName());
        } catch (IOException e) {
            logger.error("Failed to index file: {}", file.toAbsolutePath(), e);
            throw e;
        }
    }

    private String extractContent(Path file) throws IOException {
        String lowerPath = file.toString().toLowerCase();
        
        if (lowerPath.endsWith(".pdf")) {
            return extractTextFromPdf(file.toFile());
        } else {
            return Files.readString(file);
        }
    }

    private String extractTextFromPdf(File file) throws IOException {
        try (PDDocument document = Loader.loadPDF(file)) {
            PDFTextStripper stripper = new PDFTextStripper();
            String text = stripper.getText(document);
            
            text = text.replaceAll("\\r\\n", "\n");
            text = text.replaceAll("\\r", "\n");
            text = text.replaceAll("\\n{3,}", "\n\n");
            text = text.replaceAll("\\s{2,}", " ");
            
            return text.trim();
        }
    }
}