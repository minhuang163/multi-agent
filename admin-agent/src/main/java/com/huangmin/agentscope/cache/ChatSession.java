/*
 * Copyright 2024-2026 the original author or authors.
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */
package com.huangmin.agentscope.cache;

/**
 * 聊天会话信息 - 由服务端生成并通过 token 关联。
 *
 * <p>记录一个 token 对应的 sessionId / userId，用于在多轮对话间保持上下文。
 *
 * @param token     会话 token（如 tk-xxx）
 * @param sessionId AgentScope AgentState 的会话 ID（用于 MySQL 短期记忆隔离）
 * @param userId    用户 ID（用于长期记忆隔离）
 */
public record ChatSession(String token, String sessionId, String userId) {}
