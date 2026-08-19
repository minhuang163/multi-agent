package com.huangmin.agentscope.tool;

import io.agentscope.core.tool.Tool;
import java.io.File;
import java.io.IOException;
import java.nio.file.Path;
import java.nio.file.Paths;
import org.apache.pdfbox.Loader;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.text.PDFTextStripper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class PDFReaderTool {

    private static final Logger logger = LoggerFactory.getLogger(PDFReaderTool.class);
    private static final int MAX_TEXT_LENGTH = 30000;

    @Tool(description = "读取PDF文件全部内容（适合小文件）")
    public String readPdf(String filePath) {
        logger.info("readPdf called with filePath: '{}'", filePath);
        if (filePath == null || filePath.trim().isEmpty()) {
            logger.warn("readPdf: filePath is null or empty");
            return "错误：文件路径不能为空";
        }
        File file;
        try {
            file = resolvePath(filePath).toFile();
        } catch (SecurityException e) {
            return e.getMessage();
        }
        if (!file.exists()) {
            return "错误：文件不存在 - " + filePath;
        }
        if (!filePath.toLowerCase().endsWith(".pdf")) {
            return "错误：文件不是PDF格式 - " + filePath;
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
                                + "页，请用readPdfByPageRange分页读取]";
            }

            logger.info("PDF read: {}, pages: {}, chars: {}", filePath, pageCount, text.length());
            return "[PDF:" + filePath + ", pages:" + pageCount + "]\n" + text;

        } catch (IOException e) {
            logger.error("Failed to read PDF: {}", filePath, e);
            return "错误：读取失败 - " + e.getMessage();
        }
    }

    @Tool(description = "分页读取PDF，参数：filePath, startPage, endPage")
    public String readPdfByPageRange(String filePath, Integer startPage, Integer endPage) {
        if (filePath == null || filePath.trim().isEmpty()) {
            return "错误：文件路径不能为空";
        }
        if (startPage == null) {
            return "错误：起始页码不能为空";
        }
        if (endPage == null) {
            return "错误：结束页码不能为空";
        }
        File file;
        try {
            file = resolvePath(filePath).toFile();
        } catch (SecurityException e) {
            return e.getMessage();
        }
        if (!file.exists()) {
            return "错误：文件不存在 - " + filePath;
        }
        if (!filePath.toLowerCase().endsWith(".pdf")) {
            return "错误：文件不是PDF格式 - " + filePath;
        }
        if (startPage < 1) {
            return "错误：起始页码必须>=1";
        }

        try (PDDocument document = Loader.loadPDF(file)) {
            int pageCount = document.getNumberOfPages();

            if (endPage > pageCount) {
                endPage = pageCount;
            }
            if (startPage > endPage) {
                return "错误：起始页码>结束页码";
            }

            PDFTextStripper stripper = new PDFTextStripper();
            stripper.setStartPage(startPage);
            stripper.setEndPage(endPage);

            String text = stripper.getText(document);

            if (text == null || text.trim().isEmpty()) {
                return "警告：PDF第" + startPage + "-" + endPage + "页内容为空";
            }

            logger.info(
                    "PDF pages {}-{}: {}, chars: {}", startPage, endPage, filePath, text.length());

            String result =
                    "[PDF:"
                            + filePath
                            + ", pages:"
                            + startPage
                            + "-"
                            + endPage
                            + "/"
                            + pageCount
                            + "]\n"
                            + text;
            if (endPage < pageCount) {
                result += "\n\n[还有" + (pageCount - endPage) + "页未读取]";
            }
            return result;

        } catch (IOException e) {
            logger.error("Failed to read PDF pages {}-{}: {}", startPage, endPage, filePath, e);
            return "错误：读取失败 - " + e.getMessage();
        }
    }

    @Tool(description = "读取PDF单页，参数：filePath, pageNumber")
    public String readPdfPage(String filePath, Integer pageNumber) {
        if (pageNumber == null) {
            return "错误：页码不能为空";
        }
        if (pageNumber < 1) {
            return "错误：页码必须>=1";
        }
        return readPdfByPageRange(filePath, pageNumber, pageNumber);
    }

    @Tool(description = "获取PDF文件信息")
    public String pdfInfo(String filePath) {
        if (filePath == null || filePath.trim().isEmpty()) {
            return "错误：文件路径不能为空";
        }
        File file;
        try {
            file = resolvePath(filePath).toFile();
        } catch (SecurityException e) {
            return e.getMessage();
        }
        if (!file.exists()) {
            return "错误：文件不存在 - " + filePath;
        }
        if (!filePath.toLowerCase().endsWith(".pdf")) {
            return "错误：文件不是PDF格式 - " + filePath;
        }

        try (PDDocument document = Loader.loadPDF(file)) {
            int pageCount = document.getNumberOfPages();
            long fileSize = file.length();

            String sizeInfo;
            if (fileSize < 1024) {
                sizeInfo = fileSize + " B";
            } else if (fileSize < 1024 * 1024) {
                sizeInfo = String.format("%.1f KB", fileSize / 1024.0);
            } else {
                sizeInfo = String.format("%.1f MB", fileSize / (1024.0 * 1024));
            }

            return "PDF: " + filePath + "\n页数: " + pageCount + "\n大小: " + sizeInfo;

        } catch (IOException e) {
            logger.error("Failed to get PDF info: {}", filePath, e);
            return "错误：读取失败 - " + e.getMessage();
        }
    }

    private Path resolvePath(String filePath) {
        Path path = Paths.get(filePath).normalize();
        if (!path.isAbsolute()) {
            Path userDir = Paths.get(System.getProperty("user.dir")).toAbsolutePath().normalize();
            path = userDir.resolve(filePath).normalize();
        }
        if (!isPathAllowed(path)) {
            throw new SecurityException("安全限制：不允许访问项目目录之外的文件");
        }
        return path;
    }

    private boolean isPathAllowed(Path path) {
        Path userDir = Paths.get(System.getProperty("user.dir")).toAbsolutePath().normalize();
        Path workspace = Paths.get("./workspace").toAbsolutePath().normalize();
        Path docs = Paths.get("./docs").toAbsolutePath().normalize();
        return path.startsWith(userDir) || path.startsWith(workspace) || path.startsWith(docs);
    }
}
