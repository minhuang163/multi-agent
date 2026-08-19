package com.huangmin.agentscope.tool;

import com.huangmin.agentscope.permission.ToolCategory;
import com.huangmin.agentscope.permission.ToolRegistry;
import com.huangmin.agentscope.permission.UserRole;
import java.util.Arrays;
import java.util.Collections;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

public final class ToolGroupConfig {

    public static final String GROUP_SEARCH = "search";
    public static final String GROUP_READ = "read";
    public static final String GROUP_WRITE = "write";
    public static final String GROUP_DELETE = "delete";

    private static final Map<String, Set<String>> GROUP_TOOLS = Map.of(
            GROUP_SEARCH, ToolRegistry.nativeToolsOf(ToolCategory.SEARCH),
            GROUP_READ, ToolRegistry.nativeToolsOf(ToolCategory.READ),
            GROUP_WRITE, ToolRegistry.nativeToolsOf(ToolCategory.WRITE),
            GROUP_DELETE, ToolRegistry.nativeToolsOf(ToolCategory.DELETE)
    );

    private static final Map<UserRole, List<String>> ROLE_GROUPS = new EnumMap<>(UserRole.class);

    static {
        ROLE_GROUPS.put(UserRole.ADMIN, Arrays.asList(
                GROUP_SEARCH, GROUP_READ, GROUP_WRITE, GROUP_DELETE
        ));
        ROLE_GROUPS.put(UserRole.EDITOR, Arrays.asList(
                GROUP_SEARCH, GROUP_READ, GROUP_WRITE
        ));
        ROLE_GROUPS.put(UserRole.VIEWER, Arrays.asList(
                GROUP_SEARCH, GROUP_READ
        ));
        ROLE_GROUPS.put(UserRole.RESTRICTED, Arrays.asList(
                GROUP_SEARCH
        ));
        ROLE_GROUPS.put(UserRole.GUEST, Arrays.asList(
                GROUP_SEARCH
        ));
    }

    private ToolGroupConfig() {
    }

    public static Set<String> getToolsForGroup(String groupName) {
        return GROUP_TOOLS.getOrDefault(groupName, Set.of());
    }

    public static List<String> getActiveGroupsForRole(UserRole role) {
        return ROLE_GROUPS.getOrDefault(role, Collections.singletonList(GROUP_SEARCH));
    }

    public static Map<String, Set<String>> getAllGroupTools() {
        return GROUP_TOOLS;
    }
}