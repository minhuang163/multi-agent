package com.huangmin.agentscope.tool;

import com.huangmin.agentscope.config.IndexConfig;
import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.List;
import org.apache.lucene.analysis.standard.StandardAnalyzer;
import org.apache.lucene.document.Document;
import org.apache.lucene.document.Field;
import org.apache.lucene.document.StoredField;
import org.apache.lucene.document.TextField;
import org.apache.lucene.index.IndexWriter;
import org.apache.lucene.index.IndexWriterConfig;
import org.apache.lucene.store.FSDirectory;
import org.apache.pdfbox.Loader;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.text.PDFTextStripper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class IndexBuilder {
    private static final Logger logger = LoggerFactory.getLogger(IndexBuilder.class);
    
    private final String docDir;
    private final String indexPath;
    private final StandardAnalyzer analyzer = new StandardAnalyzer();
    private List<String> supportedExtensions;


    public IndexBuilder(IndexConfig config) {
        this.docDir = config.getDocDir();
        this.indexPath = config.getIndexPath();
        this.supportedExtensions = config.getSupportedExtensions();
    }


    public void buildFullIndex() throws IOException {
        Path indexDir = Paths.get(indexPath);
        Path documentDir = Paths.get(docDir);

        if (!Files.exists(documentDir)) {
            logger.warn("Document directory does not exist: {}", documentDir.toAbsolutePath());
            logger.warn("Creating empty index directory...");
            Files.createDirectories(indexDir);
            return;
        }

        logger.info("Building index from: {}", documentDir.toAbsolutePath());
        logger.info("Index will be stored at: {}", indexDir.toAbsolutePath());

        Files.createDirectories(indexDir);

        IndexWriterConfig config = new IndexWriterConfig(analyzer);
        config.setOpenMode(IndexWriterConfig.OpenMode.CREATE);

        int indexedCount = 0;

        try (IndexWriter writer = new IndexWriter(FSDirectory.open(indexDir), config)) {
            List<Path> filesToIndex = new ArrayList<>();
            Files.walk(documentDir)
                    .filter(Files::isRegularFile)
                    .filter(path -> {
                        String lowerPath = path.toString().toLowerCase();
                        return supportedExtensions.stream().anyMatch(lowerPath::endsWith);
                    })
                    .forEach(filesToIndex::add);

            logger.info("Found {} files to index", filesToIndex.size());

            for (Path file : filesToIndex) {
                try {
                    Document doc = new Document();
                    doc.add(new StoredField("path", file.toString()));
                    doc.add(new StoredField("filename", file.getFileName().toString()));

                    String content = extractContent(file);
                    if (content.isEmpty()) {
                        logger.warn("Skipping empty content file: {}", file.getFileName());
                        continue;
                    }

                    doc.add(new TextField("content", content, Field.Store.NO));
                    writer.addDocument(doc);
                    indexedCount++;
                    logger.debug("Indexed file: {}", file.getFileName());
                } catch (IOException e) {
                    logger.error("Failed to index file: {}", file.toAbsolutePath(), e);
                }
            }

            writer.commit();
        }

        logger.info("Index building completed. Total indexed: {} files", indexedCount);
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
            
            int pageCount = document.getNumberOfPages();
            logger.debug("Extracted text from PDF: {}, pages: {}, chars: {}", 
                    file.getName(), pageCount, text.length());
            
            return text.trim();
        }
    }

    /**
     * 重建索引，删除旧索引并重新构建新索引
     * @throws Exception
     */
    public void rebuildIndex() throws Exception {
        Path indexDir = Paths.get(indexPath);
        if (Files.exists(indexDir)) {
            logger.info("Deleting existing index...");
            deleteDirectory(indexDir);
        }
        buildFullIndex();
    }

    private void deleteDirectory(Path path) throws IOException {
        if (Files.isDirectory(path)) {
            Files.list(path).forEach(child -> {
                try {
                    deleteDirectory(child);
                } catch (IOException e) {
                    logger.error("Failed to delete: {}", child, e);
                }
            });
        }
        Files.delete(path);
    }
}