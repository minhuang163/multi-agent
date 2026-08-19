package com.huangmin.agentscope.tool;

import io.agentscope.core.tool.Tool;
import io.agentscope.core.tool.ToolParam;
import com.huangmin.agentscope.permission.PathPermissionChecker;
import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.Arrays;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class FileOperationTool {

    private static final Logger logger = LoggerFactory.getLogger(FileOperationTool.class);
    private static final long MAX_FILE_SIZE = 10 * 1024 * 1024;
    private static final int MAX_CONTENT_LENGTH = 50000;
    private static final String WORKSPACE_PATH = "./workspace";
    private static final String DOCS_PATH = "./docs";

    private PathPermissionChecker pathPermissionChecker;

    public FileOperationTool() {
    }

    public FileOperationTool(PathPermissionChecker pathPermissionChecker) {
        this.pathPermissionChecker = pathPermissionChecker;
    }

    public void setPathPermissionChecker(PathPermissionChecker pathPermissionChecker) {
        this.pathPermissionChecker = pathPermissionChecker;
    }

    private Path resolvePath(String filePath) {
        return resolvePath(filePath, null, "read");
    }

    private Path resolvePath(String filePath, String userId, String action) {
        Path path = Paths.get(filePath).normalize();
        if (!path.isAbsolute()) {
            Path workspace = Paths.get(WORKSPACE_PATH).toAbsolutePath().normalize();
            Path userDir = Paths.get(System.getProperty("user.dir")).toAbsolutePath().normalize();
            Path docs = Paths.get(DOCS_PATH).toAbsolutePath().normalize();
            
            Path workspacePath = workspace.resolve(filePath).normalize();
            Path userDirPath = userDir.resolve(filePath).normalize();
            Path docsPath = docs.resolve(filePath).normalize();
            
            if (workspacePath.startsWith(workspace) && workspacePath.toFile().exists()) {
                path = workspacePath;
            } else if (userDirPath.startsWith(userDir) && userDirPath.toFile().exists()) {
                path = userDirPath;
            } else if (docsPath.startsWith(docs) && docsPath.toFile().exists()) {
                path = docsPath;
            } else if (workspacePath.startsWith(workspace)) {
                path = workspacePath;
            } else if (userDirPath.startsWith(userDir)) {
                path = userDirPath;
            } else if (docsPath.startsWith(docs)) {
                path = docsPath;
            } else {
                path = userDirPath;
            }
        }
        
        if (pathPermissionChecker != null && userId != null) {
            PathPermissionChecker.PathPermissionCheckResult result = pathPermissionChecker.checkPathAccess(userId, path.toString(), action);
            if (!result.isAllowed()) {
                logger.warn("Path access denied by PathPermissionChecker: userId={}, action={}, path={}, reason={}", userId, action, path, result.getReason());
                throw new SecurityException(result.getReason());
            }
        } else if (!isPathAllowed(path)) {
            logger.warn("Path not allowed: {}", path);
            throw new SecurityException("安全限制：不允许访问项目目录之外的文件");
        }
        
        logger.info("resolvePath: '{}' -> '{}', userId={}, action={}", filePath, path, userId, action);
        return path;
    }

    private boolean isPathAllowed(Path path) {
        Path userDir = Paths.get(System.getProperty("user.dir")).toAbsolutePath().normalize();
        Path workspace = Paths.get(WORKSPACE_PATH).toAbsolutePath().normalize();
        Path docs = Paths.get(DOCS_PATH).toAbsolutePath().normalize();
        
        return path.startsWith(userDir) || path.startsWith(workspace) || path.startsWith(docs);
    }

    @Tool(name = "listFiles", description = "列出目录下的文件和子目录")
    public String listFiles(
            @ToolParam(name = "directoryPath", description = "目录路径") String directoryPath) {
        if (directoryPath == null || directoryPath.trim().isEmpty()) {
            return "错误：目录路径不能为空";
        }

        Path path;
        try {
            path = resolvePath(directoryPath);
        } catch (SecurityException e) {
            return e.getMessage();
        }
        File dir = path.toFile();
        if (!dir.exists()) {
            return "错误：目录不存在 - " + path;
        }
        if (!dir.isDirectory()) {
            return "错误：路径不是目录 - " + path;
        }

        File[] files = dir.listFiles();
        if (files == null || files.length == 0) {
            return "目录为空 - " + path;
        }

        Arrays.sort(files, (a, b) -> {
            if (a.isDirectory() && !b.isDirectory()) return -1;
            if (!a.isDirectory() && b.isDirectory()) return 1;
            return a.getName().compareTo(b.getName());
        });

        StringBuilder sb = new StringBuilder();
        sb.append("目录内容: ").append(path).append("\n");
        sb.append("=".repeat(60)).append("\n");

        for (File file : files) {
            String type = file.isDirectory() ? "[DIR]" : "[FILE]";
            String size = formatFileSize(file.length());
            String name = file.getName();
            
            sb.append(String.format("%-6s %-12s %s%n", type, size, name));
        }

        logger.info("Listed {} items in directory: {}", files.length, path);
        return sb.toString();
    }

    @Tool(name = "readFile", description = "读取文本文件内容")
    public String readFile(
            @ToolParam(name = "filePath", description = "文件路径") String filePath,
            @ToolParam(name = "offset", description = "起始行号（可选，默认从第1行开始）") Integer offset,
            @ToolParam(name = "limit", description = "读取行数（可选，默认读取全部）") Integer limit) {
        if (filePath == null || filePath.trim().isEmpty()) {
            return "错误：文件路径不能为空";
        }

        Path path;
        try {
            path = resolvePath(filePath);
        } catch (SecurityException e) {
            return e.getMessage();
        }
        File file = path.toFile();
        if (!file.exists()) {
            return "错误：文件不存在 - " + path;
        }
        if (!file.isFile()) {
            return "错误：路径不是文件 - " + path;
        }
        if (file.length() > MAX_FILE_SIZE) {
            return "错误：文件过大（超过10MB），请使用其他方式处理 - " + path;
        }

        try {
            String content = Files.readString(path, StandardCharsets.UTF_8);

            if (offset != null && offset > 1) {
                String[] lines = content.split("\n");
                if (offset > lines.length) {
                    return "错误：起始行号超过文件总行数";
                }
                
                int start = offset - 1;
                int end = limit != null ? Math.min(start + limit, lines.length) : lines.length;
                
                StringBuilder sb = new StringBuilder();
                for (int i = start; i < end; i++) {
                    sb.append(String.format("%4d: %s%n", i + 1, lines[i]));
                }
                content = sb.toString();
            }

            if (content.length() > MAX_CONTENT_LENGTH) {
                content = content.substring(0, MAX_CONTENT_LENGTH) 
                        + "\n\n[内容已截断，如需查看完整内容，请指定行范围]";
            }

            logger.info("Read file: {}, chars: {}", filePath, content.length());
            return "[文件:" + filePath + "]\n" + content;

        } catch (IOException e) {
            logger.error("Failed to read file: {}", filePath, e);
            return "错误：读取失败 - " + e.getMessage();
        }
    }

    @Tool(name = "writeFile", description = "创建或覆盖文件内容")
    public String writeFile(
            @ToolParam(name = "filePath", description = "文件路径") String filePath,
            @ToolParam(name = "content", description = "文件内容") String content) {
        if (filePath == null || filePath.trim().isEmpty()) {
            return "错误：文件路径不能为空";
        }
        if (content == null) {
            content = "";
        }

        try {
            Path path = resolvePath(filePath);
            logger.info("writeFile called with filePath: '{}', resolved to: '{}'", filePath, path);
            
            Files.createDirectories(path.getParent());
            Files.writeString(path, content, StandardCharsets.UTF_8);

            logger.info("Wrote file: {}, bytes: {}", path, content.getBytes(StandardCharsets.UTF_8).length);
            return "文件创建成功: " + path;

        } catch (SecurityException e) {
            return e.getMessage();
        } catch (IOException e) {
            logger.error("Failed to write file: {} -> {}", filePath, e.getMessage(), e);
            return "错误：写入失败 - " + e.getMessage();
        }
    }

    @Tool(name = "appendToFile", description = "向文件末尾追加内容")
    public String appendToFile(
            @ToolParam(name = "filePath", description = "文件路径") String filePath,
            @ToolParam(name = "content", description = "追加内容") String content) {
        if (filePath == null || filePath.trim().isEmpty()) {
            return "错误：文件路径不能为空";
        }
        if (content == null || content.trim().isEmpty()) {
            return "错误：追加内容不能为空";
        }

        try {
            Path path = resolvePath(filePath);
            Files.createDirectories(path.getParent());
            Files.writeString(path, content, StandardCharsets.UTF_8, 
                    java.nio.file.StandardOpenOption.CREATE, 
                    java.nio.file.StandardOpenOption.APPEND);

            logger.info("Appended to file: {}, bytes: {}", path, content.getBytes(StandardCharsets.UTF_8).length);
            return "内容追加成功: " + path;

        } catch (SecurityException e) {
            return e.getMessage();
        } catch (IOException e) {
            logger.error("Failed to append to file: {}", filePath, e);
            return "错误：追加失败 - " + e.getMessage();
        }
    }

    @Tool(name = "editFile", description = "替换文件中的指定内容")
    public String editFile(
            @ToolParam(name = "filePath", description = "文件路径") String filePath,
            @ToolParam(name = "oldContent", description = "要被替换的内容") String oldContent,
            @ToolParam(name = "newContent", description = "新内容") String newContent) {
        if (filePath == null || filePath.trim().isEmpty()) {
            return "错误：文件路径不能为空";
        }
        if (oldContent == null || oldContent.trim().isEmpty()) {
            return "错误：要被替换的内容不能为空";
        }
        if (newContent == null) {
            newContent = "";
        }

        Path path = resolvePath(filePath);
        File file = path.toFile();
        if (!file.exists()) {
            return "错误：文件不存在 - " + path;
        }
        if (!file.isFile()) {
            return "错误：路径不是文件 - " + path;
        }

        try {
            String content = Files.readString(path, StandardCharsets.UTF_8);
            
            if (!content.contains(oldContent)) {
                return "错误：未找到要替换的内容";
            }

            String newContentResult = content.replace(oldContent, newContent);
            Files.writeString(path, newContentResult, StandardCharsets.UTF_8);

            logger.info("Edited file: {}, replaced {} occurrences", path, 
                    countOccurrences(content, oldContent));
            return "文件修改成功: " + path;

        } catch (SecurityException e) {
            return e.getMessage();
        } catch (IOException e) {
            logger.error("Failed to edit file: {}", path, e);
            return "错误：修改失败 - " + e.getMessage();
        }
    }

    @Tool(name = "deleteFile", description = "删除文件或目录")
    public String deleteFile(
            @ToolParam(name = "filePath", description = "文件或目录路径") String filePath) {
        if (filePath == null || filePath.trim().isEmpty()) {
            return "错误：路径不能为空";
        }

        Path path;
        try {
            path = resolvePath(filePath);
        } catch (SecurityException e) {
            return e.getMessage();
        }
        File file = path.toFile();
        if (!file.exists()) {
            return "错误：文件或目录不存在 - " + path;
        }

        try {
            if (file.isDirectory()) {
                deleteDirectory(file);
            } else {
                Files.delete(path);
            }

            logger.info("Deleted: {}", filePath);
            return "删除成功: " + filePath;

        } catch (IOException e) {
            logger.error("Failed to delete: {}", filePath, e);
            return "错误：删除失败 - " + e.getMessage();
        }
    }

    @Tool(name = "getFileInfo", description = "获取文件或目录的详细信息")
    public String getFileInfo(
            @ToolParam(name = "filePath", description = "文件或目录路径") String filePath) {
        if (filePath == null || filePath.trim().isEmpty()) {
            return "错误：路径不能为空";
        }

        Path path;
        try {
            path = resolvePath(filePath);
        } catch (SecurityException e) {
            return e.getMessage();
        }
        File file = path.toFile();
        if (!file.exists()) {
            return "错误：文件或目录不存在 - " + path;
        }

        StringBuilder sb = new StringBuilder();
        sb.append("文件信息: ").append(path).append("\n");
        sb.append("=".repeat(60)).append("\n");

        sb.append("类型: ").append(file.isDirectory() ? "目录" : "文件").append("\n");
        sb.append("大小: ").append(formatFileSize(file.length())).append("\n");
        sb.append("路径: ").append(path).append("\n");
        sb.append("创建时间: ").append(java.time.Instant.ofEpochMilli(file.lastModified())
                .atZone(java.time.ZoneId.systemDefault()).toLocalDateTime()).append("\n");

        if (file.isDirectory()) {
            File[] files = file.listFiles();
            sb.append("子项数量: ").append(files != null ? files.length : 0).append("\n");
        } else {
            try {
                String content = Files.readString(path, StandardCharsets.UTF_8);
                sb.append("行数: ").append(content.split("\n").length).append("\n");
                sb.append("字符数: ").append(content.length()).append("\n");
            } catch (IOException e) {
                sb.append("行数: 无法读取\n");
            }
        }

        logger.info("Got file info: {}", path);
        return sb.toString();
    }

    @Tool(name = "createDirectory", description = "创建目录")
    public String createDirectory(
            @ToolParam(name = "directoryPath", description = "目录路径") String directoryPath) {
        if (directoryPath == null || directoryPath.trim().isEmpty()) {
            return "错误：目录路径不能为空";
        }

        try {
            Path path = resolvePath(directoryPath);
            Files.createDirectories(path);

            logger.info("Created directory: {}", path);
            return "目录创建成功: " + path;

        } catch (SecurityException e) {
            return e.getMessage();
        } catch (IOException e) {
            logger.error("Failed to create directory: {}", directoryPath, e);
            return "错误：创建失败 - " + e.getMessage();
        }
    }

    @Tool(name = "copyFile", description = "复制文件")
    public String copyFile(
            @ToolParam(name = "sourcePath", description = "源文件路径") String sourcePath,
            @ToolParam(name = "targetPath", description = "目标文件路径") String targetPath) {
        if (sourcePath == null || sourcePath.trim().isEmpty()) {
            return "错误：源文件路径不能为空";
        }
        if (targetPath == null || targetPath.trim().isEmpty()) {
            return "错误：目标文件路径不能为空";
        }

        Path sourcePathObj;
        try {
            sourcePathObj = resolvePath(sourcePath);
        } catch (SecurityException e) {
            return e.getMessage();
        }
        File source = sourcePathObj.toFile();
        if (!source.exists()) {
            return "错误：源文件不存在 - " + sourcePathObj;
        }
        if (!source.isFile()) {
            return "错误：源路径不是文件 - " + sourcePathObj;
        }

        try {
            Path target = resolvePath(targetPath);
            Files.createDirectories(target.getParent());
            Files.copy(sourcePathObj, target, java.nio.file.StandardCopyOption.REPLACE_EXISTING);

            logger.info("Copied file: {} -> {}", sourcePathObj, target);
            return "文件复制成功: " + sourcePathObj + " -> " + target;

        } catch (SecurityException e) {
            return e.getMessage();
        } catch (IOException e) {
            logger.error("Failed to copy file: {} -> {}", sourcePathObj, targetPath, e);
            return "错误：复制失败 - " + e.getMessage();
        }
    }

    @Tool(name = "renameFile", description = "重命名文件或目录")
    public String renameFile(
            @ToolParam(name = "oldPath", description = "原路径") String oldPath,
            @ToolParam(name = "newName", description = "新名称") String newName) {
        if (oldPath == null || oldPath.trim().isEmpty()) {
            return "错误：原路径不能为空";
        }
        if (newName == null || newName.trim().isEmpty()) {
            return "错误：新名称不能为空";
        }

        Path oldPathObj;
        try {
            oldPathObj = resolvePath(oldPath);
        } catch (SecurityException e) {
            return e.getMessage();
        }
        File oldFile = oldPathObj.toFile();
        if (!oldFile.exists()) {
            return "错误：原文件或目录不存在 - " + oldPathObj;
        }

        try {
            Path parent = oldPathObj.getParent();
            Path newPath = parent.resolve(newName);
            
            Files.move(oldPathObj, newPath, java.nio.file.StandardCopyOption.REPLACE_EXISTING);

            logger.info("Renamed: {} -> {}", oldPath, newPath);
            return "重命名成功: " + oldPath + " -> " + newPath;

        } catch (IOException e) {
            logger.error("Failed to rename: {} -> {}", oldPath, newName, e);
            return "错误：重命名失败 - " + e.getMessage();
        }
    }

    private void deleteDirectory(File dir) throws IOException {
        File[] files = dir.listFiles();
        if (files != null) {
            for (File file : files) {
                if (file.isDirectory()) {
                    deleteDirectory(file);
                } else {
                    Files.delete(file.toPath());
                }
            }
        }
        Files.delete(dir.toPath());
    }

    private String formatFileSize(long bytes) {
        if (bytes < 1024) {
            return bytes + " B";
        } else if (bytes < 1024 * 1024) {
            return String.format("%.1f KB", bytes / 1024.0);
        } else if (bytes < 1024 * 1024 * 1024) {
            return String.format("%.1f MB", bytes / (1024.0 * 1024));
        } else {
            return String.format("%.1f GB", bytes / (1024.0 * 1024 * 1024));
        }
    }

    private int countOccurrences(String content, String substring) {
        int count = 0;
        int idx = 0;
        while ((idx = content.indexOf(substring, idx)) != -1) {
            count++;
            idx += substring.length();
        }
        return count;
    }
}