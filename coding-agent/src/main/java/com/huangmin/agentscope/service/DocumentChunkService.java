package com.huangmin.agentscope.service;

import java.io.File;
import java.io.FileReader;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.regex.Pattern;
import org.apache.pdfbox.Loader;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.text.PDFTextStripper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

@Service
public class DocumentChunkService {

    private static final Logger logger = LoggerFactory.getLogger(DocumentChunkService.class);

    private static final int CHUNK_SIZE = 300;
    private static final int CHUNK_OVERLAP = 50;

    private final VectorSearchService vectorSearchService;

    public DocumentChunkService(VectorSearchService vectorSearchService) {
        this.vectorSearchService = vectorSearchService;
    }

    public List<VectorSearchService.DocumentChunk> processFile(File file) {
        String filename = file.getName();
        String extension = getFileExtension(filename);

        try {
            String content =
                    switch (extension.toLowerCase()) {
                        case "pdf" -> extractTextFromPdf(file);
                        case "md", "txt" -> extractTextFromTextFile(file);
                        default -> {
                            logger.warn("Unsupported file type: {}", extension);
                            yield "";
                        }
                    };

            if (content.isEmpty()) {
                return java.util.Collections.emptyList();
            }

            List<VectorSearchService.DocumentChunk> chunks = splitTextIntoChunks(content, filename);
            logger.info("Processed file: {}, generated {} chunks", filename, chunks.size());
            return chunks;

        } catch (Exception e) {
            logger.error("Failed to process file: {}", filename, e);
            return Collections.emptyList();
        }
    }

    public void processAndIndexFile(File file) {
        List<VectorSearchService.DocumentChunk> chunks = processFile(file);
        if (!chunks.isEmpty()) {
            vectorSearchService.addDocuments(chunks);
            logger.info("Indexed file: {}, {} chunks added", file.getName(), chunks.size());
        }
    }

    public void processAndIndexDirectory(String directoryPath) {
        File dir = new File(directoryPath);
        if (!dir.exists() || !dir.isDirectory()) {
            logger.warn("Directory does not exist: {}", directoryPath);
            return;
        }

        File[] files =
                dir.listFiles(
                        (d, name) -> {
                            String ext = getFileExtension(name);
                            return "pdf".equalsIgnoreCase(ext)
                                    || "md".equalsIgnoreCase(ext)
                                    || "txt".equalsIgnoreCase(ext);
                        });

        if (files == null || files.length == 0) {
            logger.info("No supported files found in: {}", directoryPath);
            return;
        }

        for (File file : files) {
            processAndIndexFile(file);
        }
    }

    private String extractTextFromPdf(File file) throws IOException {
        try (PDDocument document = Loader.loadPDF(file)) {
            PDFTextStripper stripper = new PDFTextStripper();
            String text = stripper.getText(document);
            return cleanText(text);
        } catch (IOException e) {
            logger.error("Failed to extract text from PDF: {}", file.getAbsolutePath(), e);
            throw e;
        }
    }

    private String extractTextFromTextFile(File file) throws IOException {
        try (FileReader reader = new FileReader(file)) {
            char[] buffer = new char[(int) file.length()];
            reader.read(buffer);
            return cleanText(new String(buffer));
        } catch (IOException e) {
            logger.error("Failed to read text file: {}", file.getAbsolutePath(), e);
            throw e;
        }
    }

    private String cleanText(String text) {
        text = text.replaceAll("\\r\\n", "\n");
        text = text.replaceAll("\\r", "\n");
        text = text.replaceAll("\\n{3,}", "\n\n");
        text = text.replaceAll("\\s{2,}", " ");
        return text.trim();
    }

    private List<VectorSearchService.DocumentChunk> splitTextIntoChunks(
            String content, String filename) {
        List<VectorSearchService.DocumentChunk> chunks = new ArrayList<>();

        String[] paragraphs = content.split("\n\n");
        StringBuilder currentChunk = new StringBuilder();
        String currentTitle = extractTitle(content);
        int chunkIndex = 0;

        for (String paragraph : paragraphs) {
            paragraph = paragraph.trim();
            if (paragraph.isEmpty()) {
                continue;
            }

            if (isTitle(paragraph)) {
                if (currentChunk.length() > 0) {
                    chunks.add(
                            new VectorSearchService.DocumentChunk(
                                    currentChunk.toString().trim(),
                                    currentTitle,
                                    filename,
                                    chunkIndex++));
                    currentChunk = new StringBuilder();
                }
                currentTitle = paragraph;
                currentChunk.append(paragraph).append("\n\n");
            } else {
                if (currentChunk.length() + paragraph.length() > CHUNK_SIZE
                        && currentChunk.length() > 0) {
                    chunks.add(
                            new VectorSearchService.DocumentChunk(
                                    currentChunk.toString().trim(),
                                    currentTitle,
                                    filename,
                                    chunkIndex++));

                    String overlap = "";
                    String[] sentences = currentChunk.toString().split("(?<=[。！？；])");
                    if (sentences.length >= 2) {
                        overlap = sentences[sentences.length - 1];
                    }
                    currentChunk = new StringBuilder(overlap);
                }
                currentChunk.append(paragraph).append("\n\n");
            }
        }

        if (currentChunk.length() > 0) {
            chunks.add(
                    new VectorSearchService.DocumentChunk(
                            currentChunk.toString().trim(), currentTitle, filename, chunkIndex));
        }

        return chunks;
    }

    private boolean isTitle(String text) {
        if (text.length() > 100) {
            return false;
        }
        Pattern titlePattern =
                Pattern.compile(
                        "^(#{1,6}\\s+.+|[一二三四五六七八九十]+[、．.]\\s*.+|[（(]\\d+[)）]\\s*.+|第[一二三四五六七八九十\\d]+[章节部分].*)$");
        return titlePattern.matcher(text).find();
    }

    private String extractTitle(String content) {
        String[] lines = content.split("\n");
        for (String line : lines) {
            line = line.trim();
            if (!line.isEmpty() && line.length() < 100) {
                return line;
            }
        }
        return "Untitled";
    }

    private String getFileExtension(String filename) {
        int lastDotIndex = filename.lastIndexOf('.');
        return lastDotIndex == -1 ? "" : filename.substring(lastDotIndex + 1);
    }
}
