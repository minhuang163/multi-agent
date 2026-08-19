package com.huangmin.agentscope;

import io.github.cdimascio.dotenv.Dotenv;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

@SpringBootApplication
public class CodingAgentApplication {

    //private static final Logger logger = LoggerFactory.getLogger(CodingAgentApplication.class);

    static void main(String[] args) {
        // loadEnv();
        // 加载.env文件（默认读取项目根目录的.env）
        Dotenv dotenv = Dotenv.load();
        // 将.env中的配置设置到系统环境变量（可选，也可直接通过dotenv.get()获取）
        dotenv.entries().forEach(entry -> System.setProperty(entry.getKey(), entry.getValue()));
        SpringApplication.run(CodingAgentApplication.class, args);
    }

    /* private static void loadEnv() {
        File envFile = Paths.get(".env").toFile();
        if (!envFile.exists()) {
            envFile = new File("eqa-agentscope/.env");
        }
        if (!envFile.exists()) {
            envFile = new File("../.env");
        }
        if (!envFile.exists()) {
            envFile = new File("../../.env");
        }

        if (envFile.exists()) {
            logger.info("Loading .env from: {}", envFile.getAbsolutePath());
            try (BufferedReader reader = new BufferedReader(new FileReader(envFile))) {
                String line;
                while ((line = reader.readLine()) != null) {
                    line = line.trim();
                    if (!line.isEmpty() && !line.startsWith("#")) {
                        int idx = line.indexOf('=');
                        if (idx > 0) {
                            String key = line.substring(0, idx).trim();
                            String value = line.substring(idx + 1).trim();
                            logger.info("Loaded env: {}={}", key, value);
                        }
                    }
                }
                logger.info("Successfully loaded .env file");
            } catch (IOException e) {
                logger.warn("Failed to load .env file: {}", e.getMessage());
            }
        } else {
            logger.info(".env file not found");
        }
    } */
}
