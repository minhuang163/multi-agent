package com.huangmin.agentscope.permission;

import com.huangmin.agentscope.config.properties.AgentProperties;
import io.agentscope.core.permission.PermissionBehavior;

import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.HashSet;
import java.util.Set;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

@Component
public class PathPermissionChecker {

    private static final Logger logger = LoggerFactory.getLogger(PathPermissionChecker.class);

    private final AgentProperties agentConfig;
    private final RoleResolver roleResolver;
    private final Set<String> allowedExtensions;
    private final Set<String> restrictedDirectories;

    public PathPermissionChecker(AgentProperties agentConfig, RoleResolver roleResolver) {
        this.agentConfig = agentConfig;
        this.roleResolver = roleResolver;
        this.allowedExtensions = new HashSet<>();
        this.allowedExtensions.add(".txt");
        this.allowedExtensions.add(".md");
        this.allowedExtensions.add(".pdf");
        this.allowedExtensions.add(".json");
        this.allowedExtensions.add(".xml");
        this.allowedExtensions.add(".yaml");
        this.allowedExtensions.add(".yml");
        this.allowedExtensions.add(".java");
        this.allowedExtensions.add(".sql");
        this.allowedExtensions.add(".csv");
        this.allowedExtensions.add(".log");
        this.allowedExtensions.add(".properties");
        this.allowedExtensions.add(".html");
        this.allowedExtensions.add(".css");
        this.allowedExtensions.add(".js");
        
        this.restrictedDirectories = new HashSet<>();
        this.restrictedDirectories.add(".git");
        this.restrictedDirectories.add("target");
        this.restrictedDirectories.add("node_modules");
        this.restrictedDirectories.add(".mvn");
        this.restrictedDirectories.add(".idea");
    }

    public PathPermissionCheckResult checkPathAccess(String userId, String filePath, String action) {
        if (filePath == null || filePath.trim().isEmpty()) {
            return PathPermissionCheckResult.deny("文件路径不能为空");
        }

        logger.info("Checking path access for user: {}, file: {}, action: {}", userId, filePath, action);
        try {
            Path path = Paths.get(filePath).normalize();
            Path absolutePath = path.isAbsolute() ? path : Paths.get(agentConfig.getWorkspace()).resolve(path).normalize();
            
            if (!isWithinAllowedRoot(absolutePath)) {
                logger.warn("Path {} is outside allowed root directories", absolutePath);
                return PathPermissionCheckResult.deny("安全限制：不允许访问项目目录之外的文件");
            }

            if (containsRestrictedDirectory(absolutePath)) {
                logger.warn("Path {} contains restricted directory", absolutePath);
                return PathPermissionCheckResult.deny("安全限制：不允许访问受保护的目录");
            }

            if (!isFileExtensionAllowed(absolutePath)) {
                logger.warn("File extension not allowed for path {}", absolutePath);
                return PathPermissionCheckResult.deny("安全限制：不允许访问该类型的文件");
            }

            if ("delete".equalsIgnoreCase(action) && isProtectedFile(absolutePath)) {
                logger.warn("Attempted to delete protected file {}", absolutePath);
                return PathPermissionCheckResult.deny("安全限制：不允许删除受保护的文件");
            }

            UserRole role = roleResolver.resolve(userId);
            PermissionBehavior behavior =
                    PermissionPolicy.behaviorFor(role, PermissionPolicy.categoryOfAction(action));
            if (behavior == PermissionBehavior.DENY) {
                logger.warn("User {} with role {} is denied to perform action {} on path {}",
                        userId, role, action, absolutePath);
                return PathPermissionCheckResult.deny("安全限制：当前角色不允许执行此操作");
            }
            if (behavior == PermissionBehavior.ASK) {
                logger.warn("User {} with role {} needs approval to perform action {} on path {}",
                        userId, role, action, absolutePath);
                return PathPermissionCheckResult.ask("需要权限确认：当前角色不允许执行此操作");
            }

            logger.info("Path access granted: userId={}, action={}, path={}, role={}", 
                    userId, action, absolutePath, role);
            return PathPermissionCheckResult.allow();
            
        } catch (Exception e) {
            logger.error("Error checking path access: {}", e.getMessage(), e);
            return PathPermissionCheckResult.deny("路径验证失败：" + e.getMessage());
        }
    }

    private boolean isWithinAllowedRoot(Path path) {
        Path workspace = Paths.get(agentConfig.getWorkspace()).toAbsolutePath().normalize();
        Path projectRoot = Paths.get(".").toAbsolutePath().normalize().getParent();
        
        return path.startsWith(workspace) || 
               path.startsWith(projectRoot.resolve("docs")) ||
               path.startsWith(projectRoot);
    }

    private boolean containsRestrictedDirectory(Path path) {
        for (Path segment : path) {
            if (restrictedDirectories.contains(segment.toString())) {
                return true;
            }
        }
        return false;
    }

    private boolean isFileExtensionAllowed(Path path) {
        String fileName = path.getFileName().toString();
        if (fileName.startsWith(".")) {
            return false;
        }
        
        int dotIndex = fileName.lastIndexOf('.');
        if (dotIndex == -1) {
            return true;
        }
        
        String extension = fileName.substring(dotIndex);
        return allowedExtensions.contains(extension.toLowerCase());
    }

    private boolean isProtectedFile(Path path) {
        String fileName = path.getFileName().toString();
        return fileName.equalsIgnoreCase("AGENTS.md") || 
               fileName.equalsIgnoreCase("MEMORY.md") ||
               fileName.equalsIgnoreCase("pom.xml") ||
               fileName.equalsIgnoreCase("application.yml") ||
               fileName.equalsIgnoreCase("application.yaml") ||
               fileName.equalsIgnoreCase("logback.xml");
    }

    public static class PathPermissionCheckResult {
        private final PermissionBehavior behavior;
        private final String reason;

        private PathPermissionCheckResult(PermissionBehavior behavior, String reason) {
            this.behavior = behavior;
            this.reason = reason;
        }

        public static PathPermissionCheckResult allow() {
            return new PathPermissionCheckResult(PermissionBehavior.ALLOW, null);
        }

        public static PathPermissionCheckResult deny(String reason) {
            return new PathPermissionCheckResult(PermissionBehavior.DENY, reason);
        }

        public static PathPermissionCheckResult ask(String reason) {
            return new PathPermissionCheckResult(PermissionBehavior.ASK, reason);
        }

        public PermissionBehavior getBehavior() {
            return behavior;
        }

        public String getReason() {
            return reason;
        }

        public boolean isAllowed() {
            return behavior == PermissionBehavior.ALLOW;
        }
    }
}