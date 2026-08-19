package com.huangmin.agentscope.nacos.a2a.config.properties;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.cloud.context.config.annotation.RefreshScope;

@RefreshScope
@ConfigurationProperties(prefix = "agentscope.nacos")
public class AgentNacosProperties {

    private boolean enabled = true;

    private String serverAddr = "127.0.0.1:8848";

    private String username;

    private String password;

    private String namespace = "public";

    private String group = "huangmin";

    private A2a a2a = new A2a();

    public boolean isEnabled() {
        return enabled;
    }

    public void setEnabled(boolean enabled) {
        this.enabled = enabled;
    }

    public String getServerAddr() {
        return serverAddr;
    }

    public void setServerAddr(String serverAddr) {
        this.serverAddr = serverAddr;
    }

    public String getUsername() {
        return username;
    }

    public void setUsername(String username) {
        this.username = username;
    }

    public String getPassword() {
        return password;
    }

    public void setPassword(String password) {
        this.password = password;
    }

    public String getNamespace() {
        return namespace;
    }

    public String getGroup() {
        return group;
    }

    public void setGroup(String group) {
        this.group = group;
    }

    public void setNamespace(String namespace) {
        this.namespace = namespace;
    }

    public A2a getA2a() {
        return a2a;
    }

    public void setA2a(A2a a2a) {
        this.a2a = a2a;
    }

    public static class A2a {

        private boolean enabled = true;

        private boolean setAsLatest = true;

        private boolean registerEndpoint = false;

        public boolean isEnabled() {
            return enabled;
        }

        public void setEnabled(boolean enabled) {
            this.enabled = enabled;
        }

        public boolean isSetAsLatest() {
            return setAsLatest;
        }

        public void setSetAsLatest(boolean setAsLatest) {
            this.setAsLatest = setAsLatest;
        }

        public boolean isRegisterEndpoint() {
            return registerEndpoint;
        }

        public void setRegisterEndpoint(boolean registerEndpoint) {
            this.registerEndpoint = registerEndpoint;
        }
    }
}