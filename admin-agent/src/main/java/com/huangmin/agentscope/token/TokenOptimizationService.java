package com.huangmin.agentscope.token;

import io.agentscope.core.message.Msg;
import com.huangmin.agentscope.config.properties.TokenProperties;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

/**
 * Token 优化服务。
 *
 * <p>提供多种 Token 优化策略，确保"Token少而精"地发送给大模型：
 * <ul>
 *     <li>上下文截断：限制历史消息数量</li>
 *     <li>消息压缩：对过长消息进行截断</li>
 *     <li>智能选择：优先保留与当前消息相关的历史消息</li>
 *     <li>对话摘要：对长对话生成摘要，保留核心信息</li>
 *     <li>Token 估算：预估总 Token 消耗</li>
 *     <li>智能缓存键：结合上下文特征生成缓存键</li>
 * </ul>
 */
@Service
public class TokenOptimizationService {

    private static final Logger log = LoggerFactory.getLogger(TokenOptimizationService.class);

    /** 平均每个中文字符对应的 Token 数 */
    private static final double CHINESE_TOKEN_RATIO = 1.0;

    /** 平均每个英文字符对应的 Token 数 */
    private static final double ENGLISH_TOKEN_RATIO = 0.25;

    /** 消息元数据（角色、时间戳等）的基础 Token 开销 */
    private static final int MESSAGE_METADATA_OVERHEAD = 8;

    /** 系统提示词的基础 Token 开销 */
    private static final int SYSTEM_PROMPT_OVERHEAD = 20;

    /** 常见中文城市名列表 */
    private static final String[] CHINESE_CITIES = {
        "北京", "上海", "广州", "深圳", "杭州", "南京", "成都", "武汉", "西安", "重庆",
        "天津", "苏州", "郑州", "长沙", "东莞", "佛山", "沈阳", "青岛", "合肥", "昆明",
        "厦门", "福州", "宁波", "无锡", "济南", "大连", "哈尔滨", "石家庄", "南宁", "贵阳"
    };

    /** 常见时间词 */
    private static final String[] TIME_WORDS = {
        "今天", "明天", "后天", "昨天", "上周", "本周", "下周", "上午", "下午", "晚上", "凌晨", "现在", "最近", "明天上午",
        "明天下午", "明天晚上"
    };

    /** 疑问词列表 */
    private static final String[] QUESTION_WORDS = {
        "什么", "怎么", "哪里", "何时", "多少", "吗", "为什么", "谁", "哪个", "几", "如何", "能否", "是否", "？", "?"
    };

    private final TokenProperties tokenProperties;

    public TokenOptimizationService(TokenProperties tokenProperties) {
        this.tokenProperties = tokenProperties;
        log.info(
                "TokenOptimizationService 初始化完成: maxHistoryMessages={}, maxMessageLength={},"
                        + " estimatedTotalTokens={}, summarizationEnabled={}",
                tokenProperties.getMaxHistoryMessages(),
                tokenProperties.getMaxMessageLength(),
                tokenProperties.getEstimatedTotalTokens(),
                tokenProperties.isSummarizationEnabled());
    }

    /**
     * 优化历史上下文消息（高级版本）。
     *
     * <p>应用以下优化策略：
     * <ol>
     *     <li>智能上下文选择：优先保留与当前消息相关的历史消息</li>
     *     <li>对话摘要（可选）：对过长对话生成摘要</li>
     *     <li>消息压缩：截断过长的消息内容</li>
     *     <li>Token 限制：确保总 Token 数不超过限制</li>
     * </ol>
     *
     * @param history 原始历史消息列表
     * @param currentMessage 当前消息（用于语义匹配）
     * @return 优化后的历史消息列表
     */
    public List<Msg> optimizeHistory(List<Msg> history, Msg currentMessage) {
        if (history == null || history.isEmpty()) {
            return new ArrayList<>();
        }

        List<Msg> optimized = new ArrayList<>(history);

        optimized = smartSelectHistory(optimized, currentMessage);
        optimized = truncateLongMessages(optimized);
        optimized = ensureTokenLimit(optimized);

        log.debug("历史消息优化完成: 原数量={}, 优化后数量={}", history.size(), optimized.size());

        return optimized;
    }

    /**
     * 优化历史上下文消息（简化版本，兼容旧接口）。
     */
    public List<Msg> optimizeHistory(List<Msg> history) {
        return optimizeHistory(history, null);
    }

    /**
     * 智能上下文选择策略。
     *
     * <p>优先保留：
     * <ol>
     *     <li>与当前消息有语义重叠的消息（包含相同的实体、关键词）</li>
     *     <li>包含实体词的消息（城市名、时间词等）</li>
     *     <li>用户的问题类消息（包含疑问词）</li>
     *     <li>最近的 N 条消息（时间优先级兜底）</li>
     * </ol>
     *
     * <p>优点：
     * - 避免简单截断导致的上下文断裂
     * - 优先保留与当前问题相关的历史信息
     * - 保证多轮对话的连贯性和准确性
     *
     * @param history 原始历史消息
     * @param currentMessage 当前消息（用于语义匹配）
     * @return 优化后的历史消息
     */
    public List<Msg> smartSelectHistory(List<Msg> history, Msg currentMessage) {
        if (history == null || history.isEmpty()) {
            return new ArrayList<>();
        }

        List<Msg> candidates = new ArrayList<>(history);
        int maxCount = tokenProperties.getMaxHistoryMessages();

        if (candidates.size() <= maxCount) {
            return candidates;
        }

        List<Msg> importantMsgs = new ArrayList<>();
        Set<Integer> importantIndices = new HashSet<>();

        for (int i = 0; i < candidates.size(); i++) {
            Msg msg = candidates.get(i);
            if (isImportantMessage(msg, currentMessage)) {
                importantMsgs.add(msg);
                importantIndices.add(i);
            }
        }

        List<Msg> recentMsgs = limitMessageCount(candidates);

        Set<Msg> resultSet = new LinkedHashSet<>();
        resultSet.addAll(importantMsgs);

        for (Msg msg : recentMsgs) {
            if (!resultSet.contains(msg)) {
                resultSet.add(msg);
                if (resultSet.size() >= maxCount) {
                    break;
                }
            }
        }

        List<Msg> result = new ArrayList<>(resultSet);
        if (result.size() > maxCount) {
            result = result.subList(0, maxCount);
        }

        log.debug(
                "智能上下文选择完成: 原数量={}, 重要消息={}, 结果数量={}",
                history.size(),
                importantMsgs.size(),
                result.size());

        return result;
    }

    /**
     * 判断消息是否重要。
     *
     * <p>重要消息特征（满足任一即可）：
     * <ol>
     *     <li>包含实体词（城市名、时间词等）</li>
     *     <li>包含数字（日期、数量等）</li>
     *     <li>是用户的问题（包含疑问词）</li>
     *     <li>与当前消息有语义重叠（包含相同的关键词）</li>
     * </ol>
     */
    private boolean isImportantMessage(Msg msg, Msg currentMessage) {
        if (msg == null || msg.getTextContent() == null) {
            return false;
        }

        String content = msg.getTextContent();
        String currentContent = currentMessage != null ? currentMessage.getTextContent() : "";

        if (containsEntity(content)) {
            return true;
        }

        if (containsNumber(content)) {
            return true;
        }

        if (isQuestion(content)) {
            return true;
        }

        if (hasSemanticOverlap(content, currentContent)) {
            return true;
        }

        return false;
    }

    /**
     * 检查是否包含实体词（城市名、时间词等）。
     */
    private boolean containsEntity(String content) {
        for (String city : CHINESE_CITIES) {
            if (content.contains(city)) {
                return true;
            }
        }
        for (String time : TIME_WORDS) {
            if (content.contains(time)) {
                return true;
            }
        }
        return false;
    }

    /**
     * 检查是否包含数字。
     */
    private boolean containsNumber(String content) {
        return content.matches(".*\\d+.*");
    }

    /**
     * 检查是否是问题。
     */
    private boolean isQuestion(String content) {
        for (String word : QUESTION_WORDS) {
            if (content.contains(word)) {
                return true;
            }
        }
        return false;
    }

    /**
     * 检查是否有语义重叠。
     */
    private boolean hasSemanticOverlap(String content, String currentContent) {
        if (currentContent == null || currentContent.isEmpty()) {
            return false;
        }

        String[] currentWords = currentContent.split("[，。、\\s]+");
        for (String word : currentWords) {
            if (word.length() > 1 && content.contains(word)) {
                return true;
            }
        }
        return false;
    }

    /**
     * 对话摘要策略。
     *
     * <p>当历史消息超过阈值时：
     * <ol>
     *     <li>对早期消息生成摘要</li>
     *     <li>将摘要作为系统提示词的一部分</li>
     *     <li>只保留最近的 N 条详细消息</li>
     * </ol>
     *
     * <p>优点：
     * - 保留关键信息的同时大幅减少 Token
     * - 避免上下文断裂导致的理解错误
     * - 适用于长对话场景
     *
     * @param history 原始历史消息
     * @param systemPrompt 系统提示词
     * @return 摘要结果（包含新的系统提示词和保留的历史消息）
     */
    public SummaryResult summarizeHistory(List<Msg> history, String systemPrompt) {
        if (history == null || history.isEmpty()) {
            return new SummaryResult(systemPrompt, history);
        }

        if (!tokenProperties.isSummarizationEnabled()) {
            return new SummaryResult(systemPrompt, history);
        }

        int threshold = tokenProperties.getSummarizationThreshold();
        if (history.size() <= threshold) {
            return new SummaryResult(systemPrompt, history);
        }

        int summaryCount = history.size() - threshold;
        List<Msg> toSummarize = history.subList(0, summaryCount);
        List<Msg> toKeep = new ArrayList<>(history.subList(summaryCount, history.size()));

        String summary = generateSummary(toSummarize);
        String newSystemPrompt = buildSystemPromptWithSummary(systemPrompt, summary);

        log.info(
                "对话摘要完成: 原消息数={}, 摘要消息数={}, 保留消息数={}", history.size(), summaryCount, toKeep.size());

        return new SummaryResult(newSystemPrompt, toKeep);
    }

    /**
     * 生成对话摘要。
     */
    private String generateSummary(List<Msg> messages) {
        StringBuilder summary = new StringBuilder();
        summary.append("【对话摘要】");

        Set<String> entities = new HashSet<>();
        Set<String> topics = new HashSet<>();

        for (Msg msg : messages) {
            if (msg == null || msg.getTextContent() == null) {
                continue;
            }

            String content = msg.getTextContent();
            extractEntities(content, entities);
            extractTopics(content, topics);
        }

        if (!entities.isEmpty()) {
            summary.append("涉及实体: ").append(String.join(", ", entities)).append("; ");
        }

        if (!topics.isEmpty()) {
            summary.append("讨论主题: ").append(String.join(", ", topics));
        }

        if (summary.length() <= "【对话摘要】".length()) {
            summary.append("（无重要信息）");
        }

        return summary.toString();
    }

    /**
     * 提取实体词。
     */
    private void extractEntities(String content, Set<String> entities) {
        for (String city : CHINESE_CITIES) {
            if (content.contains(city)) {
                entities.add(city);
            }
        }
        for (String time : TIME_WORDS) {
            if (content.contains(time)) {
                entities.add(time);
            }
        }
    }

    /**
     * 提取主题词（简化版：取消息的前几个关键词）。
     */
    private void extractTopics(String content, Set<String> topics) {
        String[] words = content.split("[，。、\\s]+");
        for (int i = 0; i < Math.min(3, words.length); i++) {
            String word = words[i];
            if (word.length() > 1 && !containsNumber(word)) {
                topics.add(word);
            }
        }
    }

    /**
     * 构建包含摘要的系统提示词。
     */
    private String buildSystemPromptWithSummary(String systemPrompt, String summary) {
        return summary + "\n\n" + systemPrompt;
    }

    /**
     * 智能缓存键生成。
     *
     * <p>缓存键 = 消息内容哈希 + 上下文特征哈希
     *
     * <p>优点：
     * - 相同问题但不同上下文不会命中缓存（避免错误）
     * - 相同问题相同上下文会命中缓存（正确场景）
     * - 大幅减少不必要的 LLM 调用
     *
     * @param message 用户消息
     * @param history 历史消息（用于提取上下文特征）
     * @return 智能缓存键
     */
    public String generateSmartCacheKey(String message, List<Msg> history) {
        String messageHash = String.valueOf(message.hashCode());
        String contextFeature = extractContextFeature(history, 3);
        return messageHash + "_" + contextFeature.hashCode();
    }

    /**
     * 提取上下文特征（最近 N 条消息的关键词）。
     */
    private String extractContextFeature(List<Msg> history, int count) {
        if (history == null || history.isEmpty()) {
            return "empty";
        }

        StringBuilder feature = new StringBuilder();

        int start = Math.max(0, history.size() - count);
        for (int i = start; i < history.size(); i++) {
            Msg msg = history.get(i);
            if (msg != null && msg.getTextContent() != null) {
                String content = msg.getTextContent();
                feature.append(content.substring(0, Math.min(20, content.length())));
            }
        }

        return feature.toString();
    }

    /**
     * 限制历史消息数量。
     */
    private List<Msg> limitMessageCount(List<Msg> messages) {
        int maxCount = tokenProperties.getMaxHistoryMessages();
        if (messages.size() <= maxCount) {
            return messages;
        }

        int removeCount = messages.size() - maxCount;
        List<Msg> result = messages.subList(removeCount, messages.size());
        log.debug("截断历史消息数量: 移除 {} 条，保留 {} 条", removeCount, result.size());
        return new ArrayList<>(result);
    }

    /**
     * 截断过长的消息内容。
     */
    private List<Msg> truncateLongMessages(List<Msg> messages) {
        int maxLength = tokenProperties.getMaxMessageLength();
        if (maxLength <= 0) {
            return messages;
        }

        return messages.stream()
                .map(msg -> truncateMessage(msg, maxLength))
                .collect(Collectors.toList());
    }

    /**
     * 截断单条消息的内容。
     */
    private Msg truncateMessage(Msg msg, int maxLength) {
        if (msg == null || msg.getTextContent() == null) {
            return msg;
        }

        String content = msg.getTextContent();
        if (content.length() <= maxLength) {
            return msg;
        }

        String truncated = content.substring(0, maxLength - 3) + "...";
        log.debug("截断消息内容: 原长度={}, 截断后长度={}", content.length(), truncated.length());
        return Msg.builder().role(msg.getRole()).textContent(truncated).build();
    }

    /**
     * 确保总 Token 数不超过限制。
     */
    private List<Msg> ensureTokenLimit(List<Msg> messages) {
        int totalLimit = tokenProperties.getEstimatedTotalTokens();
        if (totalLimit <= 0) {
            return messages;
        }

        int currentTokens = estimateTokens(messages);
        if (currentTokens <= totalLimit) {
            return messages;
        }

        List<Msg> result = new ArrayList<>();
        int accumulatedTokens = 0;

        for (int i = messages.size() - 1; i >= 0; i--) {
            Msg msg = messages.get(i);
            int msgTokens = estimateMessageTokens(msg);

            if (accumulatedTokens + msgTokens <= totalLimit) {
                result.add(0, msg);
                accumulatedTokens += msgTokens;
            } else {
                log.debug("消息 {} 超出 Token 限制，已跳过", i);
                break;
            }
        }

        log.debug(
                "Token 限制优化完成: 原 Token={}, 优化后 Token={}, 消息数量={}",
                currentTokens,
                accumulatedTokens,
                result.size());

        return result;
    }

    /**
     * 估算消息列表的总 Token 数。
     */
    public int estimateTokens(List<Msg> messages) {
        if (messages == null || messages.isEmpty()) {
            return 0;
        }

        return messages.stream().mapToInt(this::estimateMessageTokens).sum();
    }

    /**
     * 估算单条消息的 Token 数。
     */
    private int estimateMessageTokens(Msg msg) {
        if (msg == null || msg.getTextContent() == null) {
            return MESSAGE_METADATA_OVERHEAD;
        }

        String content = msg.getTextContent();
        int tokenCount = MESSAGE_METADATA_OVERHEAD;

        for (char c : content.toCharArray()) {
            if (c >= '\u4e00' && c <= '\u9fff') {
                tokenCount += CHINESE_TOKEN_RATIO;
            } else {
                tokenCount += ENGLISH_TOKEN_RATIO;
            }
        }

        return (int) Math.ceil(tokenCount);
    }

    /**
     * 估算系统提示词的 Token 数。
     */
    public int estimateSystemPromptTokens(String systemPrompt) {
        if (systemPrompt == null || systemPrompt.isEmpty()) {
            return SYSTEM_PROMPT_OVERHEAD;
        }

        int tokenCount = SYSTEM_PROMPT_OVERHEAD;

        for (char c : systemPrompt.toCharArray()) {
            if (c >= '\u4e00' && c <= '\u9fff') {
                tokenCount += CHINESE_TOKEN_RATIO;
            } else {
                tokenCount += ENGLISH_TOKEN_RATIO;
            }
        }

        return (int) Math.ceil(tokenCount);
    }

    /**
     * 获取当前配置的最大历史消息数。
     */
    public int getMaxHistoryMessages() {
        return tokenProperties.getMaxHistoryMessages();
    }

    /**
     * 获取当前配置的最大消息长度。
     */
    public int getMaxMessageLength() {
        return tokenProperties.getMaxMessageLength();
    }

    /**
     * 摘要结果记录。
     */
    public record SummaryResult(String systemPrompt, List<Msg> history) {}
}
