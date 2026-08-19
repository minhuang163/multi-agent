package com.huangmin.agentscope.tool;

import io.agentscope.core.tool.Tool;
import io.agentscope.core.tool.ToolParam;
import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Paths;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.stream.Collectors;
import org.apache.pdfbox.Loader;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.text.PDFTextStripper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class AsyncFileReader {

    private static final Logger logger = LoggerFactory.getLogger(AsyncFileReader.class);
    private static final int MAX_TEXT_LENGTH = 30000;

    @Tool(name = "readFilesParallel", description = "并行读取多个文件的内容（支持PDF、MD、TXT等格式），提升大规模文档处理效率")
    public String readFilesParallel(
            @ToolParam(name = "filePaths", description = "文件路径列表") List<String> filePaths) {
        if (filePaths == null || filePaths.isEmpty()) {
            return "错误：文件路径列表不能为空";
        }
        CompletableFuture<String>[] futures = new CompletableFuture[filePaths.size()];

        for (int i = 0; i < filePaths.size(); i++) {
            logger.info("Reading file: {}", filePaths.get(i));
            final String path = filePaths.get(i);
            futures[i] =
                    CompletableFuture.supplyAsync(
                            () -> {
                                try {
                                    if (path.toLowerCase().endsWith(".pdf")) {
                                        return readPdfContent(path);
                                    } else {
                                        return Files.readString(Paths.get(path));
                                    }
                                } catch (IOException e) {
                                    logger.error("Error reading file: {}", path, e);
                                    return "读取失败: " + path;
                                } catch (Exception e) {
                                    logger.error("Error processing file: {}", path, e);
                                    return "处理失败: " + path;
                                }
                            });
        }

        return CompletableFuture.allOf(futures)
                .thenApply(
                        v ->
                                java.util.Arrays.stream(futures)
                                        .map(CompletableFuture::join)
                                        .collect(Collectors.joining("\n---\n")))
                .join();
    }

    private String readPdfContent(String filePath) throws IOException {
        File file = new File(filePath);
        if (!file.exists()) {
            return "错误：文件不存在 - " + filePath;
        }

        try (PDDocument document = Loader.loadPDF(file)) {
            PDFTextStripper stripper = new PDFTextStripper();
            String text = stripper.getText(document);

            if (text == null || text.trim().isEmpty()) {
                return "警告：PDF内容为空 - " + filePath;
            }

            int pageCount = document.getNumberOfPages();

            if (text.length() > MAX_TEXT_LENGTH) {
                text =
                        text.substring(0, MAX_TEXT_LENGTH)
                                + "\n\n[内容已截断，共"
                                + pageCount
                                + "页]";
            }

            logger.info("PDF read: {}, pages: {}, chars: {}", filePath, pageCount, text.length());
            return "[PDF:" + filePath + ", pages:" + pageCount + "]\n" + text;
        }
    }
}