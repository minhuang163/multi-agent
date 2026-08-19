
# EQA Agent 系统使用指南

## 1. 系统概述

EQA Agent 是一个基于 AgentScope Java 2.0 框架构建的企业级智能文档问答系统。系统通过检索外部知识库中的相关文档，并将其与用户提问结合，生成准确、可靠的回答。

## 2. 核心功能

### 2.1 文档管理
- 支持上传本地文档（TXT、MD、PDF、DOC/DOCX）
- 支持文档批量导入
- 支持文档删除与更新
- 支持文档元数据管理

### 2.2 检索功能
- 支持关键词搜索
- 支持文件内容读取
- 支持多轮检索

### 2.3 问答功能
- 支持基于检索结果生成回答
- 支持多轮对话上下文保持
- 支持引用来源标注
- 支持流式输出回答

## 3. 技术架构

系统采用 HarnessAgent + Subagent 的架构模式：
- 主 Agent：负责问答协调和用户交互
- 子 Agent（doc_reader）：负责文档检索

## 4. API 接口

### 4.1 文档管理接口
- POST /api/docs - 上传文档
- GET /api/docs - 获取文档列表
- GET /api/docs/{id} - 获取文档详情
- DELETE /api/docs/{id} - 删除文档

### 4.2 问答接口
- POST /api/chat - 发起对话
- POST /api/chat/stream - 流式对话

## 5. 配置说明

### 5.1 环境变量
- DASHSCOPE_API_KEY：阿里云通义千问 API Key

### 5.2 配置项
- agent.model.name：模型名称，默认 dashscope:qwen-plus
- agent.workspace.path：工作区路径，默认 ./workspace
- docs.storage.path：文档存储路径，默认 ./docs

## 6. 使用示例

### 6.1 上传文档
```bash
curl -X POST http://localhost:28612/api/docs \
  -F "file=@document.pdf"
```

### 6.2 发起问答
```bash
curl -X POST http://localhost:28612/api/chat \
  -H "Content-Type: application/json" \
  -d '{"question": "如何配置系统？"}'
```
