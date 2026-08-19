package com.huangmin.agentscope.permission;

import java.util.Arrays;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * 工具注册表 —— 工具分类的唯一事实来源。
 *
 * <p>每个工具在此登记：工具名、分类（{@link ToolCategory}）、是否原生工具（注册进 coding-agent
 * toolkit）。
 *
 * <p>消费方：
 * <ul>
 *   <li>{@link DynamicPermissionProvider}：权限中间件与 permissionContext 规则构建</li>
 *   <li>{@code ToolGroupConfig}：按分类派生原生工具组（search/read/write/delete）</li>
 * </ul>
 *
 * <p>新增工具只需在此登记一处，避免遗漏分类导致的"默认放行/默认拒绝"漏洞。
 */
public enum ToolRegistry {

    // ===================== 原生 coding-agent 工具（注册进 toolkit） =====================
    SEARCH_FILES("searchFiles", ToolCategory.SEARCH, true),
    VECTOR_SEARCH("vectorSearch", ToolCategory.SEARCH, true),
    VECTOR_SEARCH_TOP_K("vectorSearchWithTopK", ToolCategory.SEARCH, true),
    GET_DOCUMENT_COUNT("getDocumentCount", ToolCategory.SEARCH, true),
    CHECK_VECTOR_STORE("checkVectorStore", ToolCategory.SEARCH, true),
    READ_FILES_PARALLEL("readFilesParallel", ToolCategory.READ, true),
    READ_PDF("readPdf", ToolCategory.READ, true),
    READ_PDF_BY_PAGE_RANGE("readPdfByPageRange", ToolCategory.READ, true),
    READ_PDF_PAGE("readPdfPage", ToolCategory.READ, true),
    PDF_INFO("pdfInfo", ToolCategory.READ, true),
    LIST_FILES("listFiles", ToolCategory.READ, true),
    READ_FILE("readFile", ToolCategory.READ, true),
    GET_FILE_INFO("getFileInfo", ToolCategory.READ, true),
    WRITE_FILE("writeFile", ToolCategory.WRITE, true),
    APPEND_TO_FILE("appendToFile", ToolCategory.WRITE, true),
    EDIT_FILE("editFile", ToolCategory.WRITE, true),
    CREATE_DIRECTORY("createDirectory", ToolCategory.WRITE, true),
    COPY_FILE("copyFile", ToolCategory.WRITE, true),
    RENAME_FILE("renameFile", ToolCategory.WRITE, true),
    DELETE_FILE("deleteFile", ToolCategory.DELETE, true),

    // ===================== Harness 框架工具（不注册进 coding-agent toolkit） =====================
    LIST_FILES_H("list_files", ToolCategory.READ, false),
    READ_FILE_H("read_file", ToolCategory.READ, false),
    GLOB_FILES("glob_files", ToolCategory.READ, false),
    GREP_FILES("grep_files", ToolCategory.READ, false),
    MEMORY_GET("memory_get", ToolCategory.READ, false),
    MEMORY_SEARCH("memory_search", ToolCategory.SEARCH, false),
    SESSION_SEARCH("session_search", ToolCategory.SEARCH, false),
    SESSION_LIST("session_list", ToolCategory.SEARCH, false),
    SESSION_HISTORY("session_history", ToolCategory.SEARCH, false),
    AGENT_LIST("agent_list", ToolCategory.SEARCH, false),
    TASK_LIST("task_list", ToolCategory.SEARCH, false),
    TASK_OUTPUT("task_output", ToolCategory.SEARCH, false),
    WAIT_ASYNC_RESULTS("wait_async_results", ToolCategory.SEARCH, false),
    WRITE_FILE_H("write_file", ToolCategory.WRITE, false),
    EDIT_FILE_H("edit_file", ToolCategory.WRITE, false),
    MEMORY_SAVE("memory_save", ToolCategory.WRITE, false),
    AGENT_SPAWN("agent_spawn", ToolCategory.WRITE, false),
    AGENT_SEND("agent_send", ToolCategory.WRITE, false),
    TASK_CANCEL("task_cancel", ToolCategory.WRITE, false),
    DELETE_FILE_H("delete_file", ToolCategory.DELETE, false),
    EXECUTE("execute", ToolCategory.EXECUTE, false);

    private final String toolName;
    private final ToolCategory category;
    private final boolean nativeTool;

    ToolRegistry(String toolName, ToolCategory category, boolean nativeTool) {
        this.toolName = toolName;
        this.category = category;
        this.nativeTool = nativeTool;
    }

    public String toolName() {
        return toolName;
    }

    public ToolCategory category() {
        return category;
    }

    public boolean isNative() {
        return nativeTool;
    }

    public static List<ToolRegistry> nativeTools() {
        return Arrays.stream(values()).filter(ToolRegistry::isNative).toList();
    }

    public static List<ToolRegistry> harnessTools() {
        return Arrays.stream(values()).filter(t -> !t.isNative()).toList();
    }

    public static List<ToolRegistry> allTools() {
        return Arrays.asList(values());
    }

    public static Set<String> nativeToolsOf(ToolCategory category) {
        return Arrays.stream(values())
                .filter(t -> t.isNative() && t.category == category)
                .map(ToolRegistry::toolName)
                .collect(Collectors.toSet());
    }

    public static ToolCategory categoryOf(String toolName) {
        if (toolName == null) {
            return null;
        }
        for (ToolRegistry t : values()) {
            if (t.toolName.equals(toolName)) {
                return t.category;
            }
        }
        return null;
    }
}