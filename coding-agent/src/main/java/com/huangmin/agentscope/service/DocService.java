package com.huangmin.agentscope.service;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.List;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import com.huangmin.agentscope.config.properties.AgentProperties;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

@Service
public class DocService {

    private static final Logger logger = LoggerFactory.getLogger(DocService.class);

    private final AgentProperties agentConfig;
    private final DocumentChunkService documentChunkService;
    public DocService(AgentProperties agentConfig, DocumentChunkService documentChunkService) {
        this.agentConfig = agentConfig;
        this.documentChunkService = documentChunkService;
    }

    public String uploadDocument(MultipartFile file) throws IOException {
        Path docsPath = Path.of("./docs");

        if (!Files.exists(docsPath)) {
            Files.createDirectories(docsPath);
            logger.info("Created docs directory: {}", docsPath.toAbsolutePath());
        }

        String originalFilename = file.getOriginalFilename();
        if (originalFilename == null || originalFilename.isEmpty()) {
            throw new IllegalArgumentException("文件名不能为空");
        }

        Path targetPath = resolveDocumentPath(originalFilename);

        if (Files.exists(targetPath)) {
            int dotIndex = originalFilename.lastIndexOf('.');
            String baseName = dotIndex > 0 ? originalFilename.substring(0, dotIndex) : originalFilename;
            String extension = dotIndex > 0 ? originalFilename.substring(dotIndex) : "";
            int counter = 1;
            while (Files.exists(targetPath)) {
                targetPath = docsPath.resolve(baseName + "_" + counter + extension);
                counter++;
            }
        }

        Files.copy(file.getInputStream(), targetPath, StandardCopyOption.REPLACE_EXISTING);

        logger.info("Document uploaded successfully: {}", targetPath.toAbsolutePath());

        try {
            documentChunkService.processAndIndexFile(targetPath.toFile());
            logger.info("Document indexed to Elasticsearch: {}", targetPath.toAbsolutePath());
        } catch (Exception e) {
            logger.error("Failed to index document to Elasticsearch: {}", e.getMessage());
        }

        return targetPath.toString();
    }

    public List<String> listDocuments() throws IOException {
        Path docsPath = Path.of("./docs");

        if (!Files.exists(docsPath)) {
            return List.of();
        }

        try (Stream<Path> paths = Files.list(docsPath)) {
            return paths.filter(Files::isRegularFile)
                    .map(Path::getFileName)
                    .map(Path::toString)
                    .collect(Collectors.toList());
        }
    }

    public void deleteDocument(String filename) throws IOException {
        Path filePath = resolveDocumentPath(filename);

        if (!Files.exists(filePath)) {
            throw new IllegalArgumentException("文件不存在: " + filename);
        }

        Files.delete(filePath);
        logger.info("Document deleted: {}", filePath.toAbsolutePath());
    }

    public byte[] getDocument(String filename) throws IOException {
        Path filePath = resolveDocumentPath(filename);

        if (!Files.exists(filePath)) {
            logger.error("文件不存在: {}", filePath.toAbsolutePath());
            throw new IllegalArgumentException("文件不存在: " + filename);
        }

        try {
            return Files.readAllBytes(filePath);
        } catch (IOException e) {
            logger.error("Failed to read document: {}", filePath.toAbsolutePath(), e);
            throw e;
        }
    }

    private Path resolveDocumentPath(String filename) {
        if (filename == null || filename.isBlank()) {
            throw new IllegalArgumentException("文件名不能为空");
        }

        Path docsPath = Path.of("./docs").toAbsolutePath().normalize();
        Path targetPath = docsPath.resolve(filename).normalize();

        if (!targetPath.startsWith(docsPath)) {
            throw new IllegalArgumentException("非法文件名: " + filename);
        }
        return targetPath;
    }
}
