package com.huangmin.agentscope.permission;

import com.huangmin.agentscope.config.properties.AgentProperties;
import io.agentscope.core.permission.PermissionBehavior;
import io.agentscope.core.permission.PermissionContextState;
import io.agentscope.core.permission.PermissionMode;
import io.agentscope.core.permission.PermissionRule;

import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.HashSet;
import java.util.Set;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

@Component
public class DynamicPermissionProvider {

    private static final Logger logger = LoggerFactory.getLogger(DynamicPermissionProvider.class);

    private final AgentProperties agentConfig;
    private final RoleResolver roleResolver;

    public DynamicPermissionProvider(AgentProperties agentConfig, RoleResolver roleResolver) {
        this.agentConfig = agentConfig;
        this.roleResolver = roleResolver;
    }

    public PermissionContextState getPermissionContext(String userId) {
        UserRole role = roleResolver.resolve(userId);
        logger.info("User {} resolved to role {}", userId, role);

        PermissionContextState.Builder builder =
                PermissionContextState.builder().mode(PermissionMode.DEFAULT);
        configurePermissionsForRole(builder, role);
        return builder.build();
    }

    public PermissionContextState getAllowAllContext() {
        PermissionContextState.Builder builder =
                PermissionContextState.builder().mode(PermissionMode.DEFAULT);
        ToolRegistry.allTools().forEach(t -> addRule(builder, t.toolName(), PermissionBehavior.ALLOW));
        return builder.build();
    }

    public PermissionBehavior getPermissionBehavior(String userId, String toolName) {
        UserRole role = roleResolver.resolve(userId);
        ToolCategory category = ToolRegistry.categoryOf(toolName);
        logger.debug(
                "Getting permission behavior for userId={}, role={}, tool={}, category={}",
                userId,
                role,
                toolName,
                category);
        return PermissionPolicy.behaviorFor(role, category);
    }

    private void configurePermissionsForRole(PermissionContextState.Builder builder, UserRole role) {
        ToolRegistry.nativeTools()
                .forEach(t -> addRule(builder, t.toolName(), PermissionPolicy.behaviorFor(role, t.category())));
        ToolRegistry.harnessTools()
                .forEach(t -> addRule(builder, t.toolName(), PermissionPolicy.behaviorFor(role, t.category())));
        logger.info("Configured {} permissions", role);
    }

    private void addRule(
            PermissionContextState.Builder builder, String toolName, PermissionBehavior behavior) {
        PermissionRule rule = new PermissionRule(toolName, null, behavior, "userSettings");
        switch (behavior) {
            case ALLOW:
                builder.addAllowRule(toolName, rule);
                break;
            case ASK:
                builder.addAskRule(toolName, rule);
                break;
            case DENY:
                builder.addDenyRule(toolName, rule);
                break;
            default:
                builder.addAllowRule(toolName, rule);
        }
    }

    public Set<String> getAllowedFilePaths(String userId) {
        Set<String> allowedPaths = new HashSet<>();
        Path workspace = Paths.get(agentConfig.getWorkspace()).toAbsolutePath().normalize();

        allowedPaths.add(workspace.toString());
        allowedPaths.add(workspace.resolve("knowledge").toString());
        allowedPaths.add(workspace.resolve("memory").toString());
        allowedPaths.add(workspace.resolve("skills").toString());

        UserRole role = roleResolver.resolve(userId);
        if (role == UserRole.ADMIN || role == UserRole.EDITOR) {
            allowedPaths.add(workspace.resolve("agents").toString());
            allowedPaths.add(workspace.resolve("tasks").toString());
        }

        return allowedPaths;
    }
}