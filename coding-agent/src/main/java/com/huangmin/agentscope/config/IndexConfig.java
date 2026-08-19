package com.huangmin.agentscope.config;

import java.util.List;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.context.annotation.Configuration;

@Configuration
@ConfigurationProperties(prefix = "index.lucene")
public class IndexConfig {

    private String docDir = "./docs";
    private String indexPath = "./lucene_index";
    private List<String> supportedExtensions = List.of(".txt", ".md", ".java", ".xml", ".json", ".yml", ".yaml", ".pdf");

    public String getDocDir() {
        return docDir;
    }

    public void setDocDir(String docDir) {
        this.docDir = docDir;
    }

    public String getIndexPath() {
        return indexPath;
    }

    public void setIndexPath(String indexPath) {
        this.indexPath = indexPath;
    }

    public List<String> getSupportedExtensions() {
        return supportedExtensions;
    }

    public void setSupportedExtensions(List<String> supportedExtensions) {
        this.supportedExtensions = supportedExtensions;
    }
}