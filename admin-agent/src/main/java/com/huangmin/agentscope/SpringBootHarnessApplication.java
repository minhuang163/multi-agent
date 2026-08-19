package com.huangmin.agentscope;

import io.github.cdimascio.dotenv.Dotenv;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

@SpringBootApplication
public class SpringBootHarnessApplication {

    static void main(String[] args) {

        // 加载.env文件（默认读取项目根目录的.env）
        Dotenv dotenv = Dotenv.load();
        // 将.env中的配置设置到系统环境变量（可选，也可直接通过dotenv.get()获取）
        dotenv.entries().forEach(entry -> System.setProperty(entry.getKey(), entry.getValue()));
        SpringApplication.run(SpringBootHarnessApplication.class, args);

        /*Properties dotenvProperties = loadDotenv();;
        SpringApplication app = new SpringApplication(SpringBootHarnessApplication.class);
        if (!dotenvProperties.isEmpty()) {
            app.setDefaultProperties(dotenvProperties);
        }
        app.run(args);*/

    }

/*    private static Properties loadDotenv() {
        Properties props = new Properties();

        // 按候选路径查找 .env：兼容从项目根目录、模块目录等不同工作目录启动
        String[] candidates = {
            ".env",
            "admin-agent/.env",
            "admin-agent\\.env",
            "../.env",
            "../admin-agent/.env",
            "../admin-agent\\.env"
        };
        File file = null;
        for (String path : candidates) {
            File f = new File(path);
            if (f.exists() && f.isFile()) {
                file = f;
                break;
            }
        }
        if (file == null) {
            System.err.println("[Dotenv] .env file NOT found. user.dir=" + System.getProperty("user.dir"));
            System.err.println("[Dotenv] Searched candidates: " + String.join(", ", candidates));
            return props;
        }

        int count = 0;

        try (BufferedReader reader = new BufferedReader(new FileReader(file))) {
            String line;
            while ((line = reader.readLine()) != null) {
                line = line.trim();
                if (line.isEmpty() || line.startsWith("#")) {
                    continue;
                }
                if (line.startsWith("export ")) {
                    line = line.substring(7).trim();
                }
                int eqIdx = line.indexOf('=');
                if (eqIdx <= 0) {
                    continue;
                }
                String key = line.substring(0, eqIdx).trim();
                String value = line.substring(eqIdx + 1).trim();
                if (value.startsWith("\"") && value.endsWith("\"")) {
                    value = value.substring(1, value.length() - 1);
                } else if (value.startsWith("'") && value.endsWith("'")) {
                    value = value.substring(1, value.length() - 1);
                }
                if (!key.isEmpty()) {
                    // 同时设置到 System Properties 和 Spring DefaultProperties
                    System.setProperty(key, value);
                    props.setProperty(key, value);
                    count++;
                }
            }
        } catch (Exception e) {
            System.err.println("[Dotenv] Failed to load .env: " + e.getMessage());
            return props;
        }

        if (count > 0) {
            System.out.println("[Dotenv] Loaded " + count + " variables from " + file.getAbsolutePath());
        } else {
            System.err.println("[Dotenv] File found but no variables loaded: " + file.getAbsolutePath());
        }

        return props;
    }*/
}