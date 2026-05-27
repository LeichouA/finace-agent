package com.finance.agent.core.agent;

import com.fasterxml.jackson.annotation.JsonProperty;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.Data;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.util.*;

/**
 * 意图识别器（优化版）
 *
 * 双层意图识别机制：
 * 1. 代码层：关键词快速匹配，高置信度直接返回
 * 2. LLM层：复杂意图使用 LLM 辅助识别
 *
 * 优化点：
 * - 使用 Jackson 解析 JSON
 * - 添加 Few-Shot 示例
 * - 支持同义词和否定句
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class IntentDetector {

    private final ChatModel chatModel;
    private final ObjectMapper objectMapper = new ObjectMapper();

    @Value("${agent.intent.llm-enabled:true}")
    private boolean llmEnabled = true;

    @Value("${agent.intent.confidence-threshold:0.7}")
    private double confidenceThreshold = 0.7;

    /**
     * 意图类型
     */
    public enum Intent {
        VOUCHER_GENERATE("凭证生成", AgentType.VOUCHER),
        VOUCHER_AUDIT("凭证审核", AgentType.VOUCHER),
        VOUCHER_QUERY("凭证查询", AgentType.VOUCHER),
        REPORT_GENERATE("报表生成", AgentType.REPORT),
        REPORT_ANALYSIS("报表分析", AgentType.REPORT),
        TAX_CALCULATE("税务计算", AgentType.TAX),
        TAX_RISK("税务风险", AgentType.TAX),
        ACCOUNT_QUERY("账务查询", AgentType.QUERY),
        DATA_ANALYSIS("数据分析", AgentType.QUERY),
        AUDIT("合规审计", AgentType.AUDIT),
        RISK_WARNING("风险预警", AgentType.AUDIT),
        VENDOR_ANALYSIS("供应商分析", AgentType.VENDOR),
        MULTI_COLLABORATION("多任务协作", AgentType.ROUTER),
        CHAT("通用对话", AgentType.ROUTER);

        private final String desc;
        private final AgentType defaultAgent;

        Intent(String desc, AgentType defaultAgent) {
            this.desc = desc;
            this.defaultAgent = defaultAgent;
        }

        public String getDesc() { return desc; }
        public AgentType getDefaultAgent() { return defaultAgent; }
    }

    /**
     * 意图识别结果
     */
    @Data
    public static class IntentResult implements java.io.Serializable {
        private static final long serialVersionUID = 1L;

        private Intent intent;
        private double confidence;
        private List<AgentType> recommendedAgents;
        private Map<String, Object> extractedParams;
        private String reason;
        private Map<String, Object> entities;

        public IntentResult() {
            this.recommendedAgents = new ArrayList<>();
            this.extractedParams = new HashMap<>();
            this.entities = new HashMap<>();
        }

        public IntentResult(Intent intent, double confidence, List<AgentType> recommendedAgents) {
            this();
            this.intent = intent;
            this.confidence = confidence;
            this.recommendedAgents = recommendedAgents;
        }

        public IntentResult(Intent intent, double confidence, List<AgentType> recommendedAgents,
                           Map<String, Object> extractedParams, String reason) {
            this();
            this.intent = intent;
            this.confidence = confidence;
            this.recommendedAgents = recommendedAgents;
            this.extractedParams = extractedParams != null ? extractedParams : new HashMap<>();
            this.reason = reason;
        }

        public IntentResult withParam(String key, Object value) {
            this.extractedParams.put(key, value);
            return this;
        }
    }

    /**
     * LLM 响应结构
     */
    @Data
    public static class LLMIntentResponse {
        @JsonProperty("intent")
        private String intent;

        @JsonProperty("confidence")
        private double confidence;

        @JsonProperty("agents")
        private List<String> agents;

        @JsonProperty("reason")
        private String reason;

        @JsonProperty("entities")
        private Map<String, Object> entities;
    }

    // 意图关键词映射（包含同义词）
    private static final Map<Intent, List<String>> INTENT_KEYWORDS = new EnumMap<>(Intent.class);

    // 同义词映射
    private static final Map<String, String> SYNONYMS = new HashMap<>();

    static {
        // 初始化同义词
        SYNONYMS.put("做账", "记账");
        SYNONYMS.put("录入", "生成");
        SYNONYMS.put("查账", "查询");
        SYNONYMS.put("看看", "查询");
        SYNONYMS.put("算一下", "计算");
        SYNONYMS.put("帮我", "");
        SYNONYMS.put("请", "");

        // 凭证相关
        INTENT_KEYWORDS.put(Intent.VOUCHER_GENERATE, Arrays.asList(
            "生成凭证", "做凭证", "记账", "分录", "借贷", "收到投资", "销售收款", "采购付款",
            "报销", "工资", "银行收款", "开票", "入账", "凭证生成", "怎么做凭证", "录入凭证",
            "新建凭证", "制作凭证", "填写凭证"
        ));

        INTENT_KEYWORDS.put(Intent.VOUCHER_AUDIT, Arrays.asList(
            "审核凭证", "凭证审核", "检查凭证", "复核凭证", "审批凭证"
        ));

        INTENT_KEYWORDS.put(Intent.VOUCHER_QUERY, Arrays.asList(
            "查询凭证", "查凭证", "凭证号", "凭证列表", "看看凭证", "找凭证"
        ));

        // 报表相关
        INTENT_KEYWORDS.put(Intent.REPORT_GENERATE, Arrays.asList(
            "生成报表", "资产负债表", "利润表", "现金流量表", "财务报表", "三大报表",
            "生成资产负债表", "生成利润表", "生成现金流量表", "报表编制", "出报表"
        ));

        INTENT_KEYWORDS.put(Intent.REPORT_ANALYSIS, Arrays.asList(
            "报表分析", "财务分析", "分析报表", "解读报表", "看报表"
        ));

        // 税务相关
        INTENT_KEYWORDS.put(Intent.TAX_CALCULATE, Arrays.asList(
            "算税", "计算税费", "增值税", "企业所得税", "个税", "个人所得税",
            "要交多少税", "应交税费", "税负", "进项税", "销项税", "税费计算", "算一下税"
        ));

        INTENT_KEYWORDS.put(Intent.TAX_RISK, Arrays.asList(
            "税务风险", "税局预警", "税务检查", "合规检查", "税务合规"
        ));

        // 查询相关
        INTENT_KEYWORDS.put(Intent.ACCOUNT_QUERY, Arrays.asList(
            "查询", "余额", "账上", "科目余额", "明细账", "总账", "发生额",
            "应收账款", "应付账款", "银行存款", "有多少钱", "查账", "账面"
        ));

        INTENT_KEYWORDS.put(Intent.DATA_ANALYSIS, Arrays.asList(
            "分析", "对比", "趋势", "多维度", "部门分析", "项目分析", "经营分析"
        ));

        // 审计相关
        INTENT_KEYWORDS.put(Intent.AUDIT, Arrays.asList(
            "审计", "合规", "检查", "核查", "审查", "内审"
        ));

        INTENT_KEYWORDS.put(Intent.RISK_WARNING, Arrays.asList(
            "风险", "预警", "警示", "异常", "风险点"
        ));

        // 供应商分析
        INTENT_KEYWORDS.put(Intent.VENDOR_ANALYSIS, Arrays.asList(
            "供应商", "供应商分析", "销售分析", "毛利", "成本分析", "药材销售",
            "采购分析", "供应商排名", "供应商对账", "供应商风险"
        ));
    }

    // 否定词列表
    private static final List<String> NEGATION_WORDS = Arrays.asList(
        "不要", "不用", "别", "不", "取消", "撤销", "删除"
    );

    // 复合意图关键词
    private static final List<String[]> COMPOUND_INTENTS = Arrays.asList(
        new String[]{"生成凭证", "审核"},
        new String[]{"生成凭证", "保存"},
        new String[]{"生成报表", "分析"},
        new String[]{"生成报表", "税负"},
        new String[]{"查询", "分析", "风险"},
        new String[]{"凭证", "审核"},
        new String[]{"做完", "审核"},
        new String[]{"报表", "税务"},
        new String[]{"分析", "建议"}
    );

    /**
     * 检测用户意图（带上下文）
     *
     * @param message 当前消息
     * @param conversationHistory 对话历史（最近几轮）
     */
    public IntentResult detect(String message, String conversationHistory) {
        if (message == null || message.trim().isEmpty()) {
            return new IntentResult(Intent.CHAT, 0.0, Collections.singletonList(AgentType.ROUTER));
        }

        String processedMsg = preprocessMessage(message);
        String lowerMsg = processedMsg.toLowerCase();

        // 检查是否为追问/指代消解
        if (isFollowUpQuestion(message, conversationHistory)) {
            return detectFollowUpIntent(message, conversationHistory);
        }

        // 检查否定句
        if (isNegationSentence(message)) {
            log.debug("检测到否定句: {}", message);
            return new IntentResult(Intent.CHAT, 0.8, Collections.singletonList(AgentType.ROUTER))
                    .withParam("negation", true);
        }

        // 1. 检测复合意图
        List<Intent> compoundIntents = detectCompoundIntent(lowerMsg);
        if (!compoundIntents.isEmpty()) {
            List<AgentType> agents = new ArrayList<>();
            for (Intent intent : compoundIntents) {
                if (!agents.contains(intent.getDefaultAgent())) {
                    agents.add(intent.getDefaultAgent());
                }
            }
            log.debug("检测到复合意图: {}, 需要 Agents: {}", compoundIntents, agents);
            return new IntentResult(
                Intent.MULTI_COLLABORATION,
                0.95,
                agents,
                Map.of("compoundIntents", compoundIntents),
                "复合意图检测"
            );
        }

        // 2. 代码层关键词匹配
        IntentResult codeResult = detectByKeywords(lowerMsg);

        // 3. 置信度足够高则直接返回
        if (codeResult.getConfidence() >= confidenceThreshold) {
            log.debug("代码层意图识别成功: intent={}, confidence={}",
                    codeResult.getIntent(), codeResult.getConfidence());
            return codeResult;
        }

        // 4. LLM 增强识别（带上下文）
        if (llmEnabled && chatModel != null) {
            try {
                IntentResult llmResult = detectByLLMWithContext(message, conversationHistory);
                if (llmResult != null && llmResult.getConfidence() > codeResult.getConfidence()) {
                    log.debug("LLM 增强识别结果: intent={}, confidence={}",
                            llmResult.getIntent(), llmResult.getConfidence());
                    return llmResult;
                }
            } catch (Exception e) {
                log.warn("LLM 意图识别失败，使用代码层结果: {}", e.getMessage());
            }
        }

        return codeResult;
    }

    /**
     * 检测用户意图（无上下文）
     */
    public IntentResult detect(String message) {
        return detect(message, null);
    }

    /**
     * 判断是否为追问
     */
    private boolean isFollowUpQuestion(String message, String history) {
        if (history == null || history.isEmpty()) {
            return false;
        }

        // 追问特征词
        String[] followUpPatterns = {
            "哪", "哪些", "哪个", "哪个是", "分别是",
            "为什么", "原因是", "怎么回事",
            "详细", "具体", "列出", "展开",
            "第", "前几", "后几",
            "这家", "那家", "这些", "那些",
            "他们", "它们", "其"
        };

        String lowerMsg = message.toLowerCase();
        for (String pattern : followUpPatterns) {
            if (lowerMsg.contains(pattern)) {
                return true;
            }
        }

        // 检查是否包含数字追问（如"哪17家"）
        if (lowerMsg.matches(".*[多少几\\d]+.*(家|个|条|笔).*")) {
            return true;
        }

        return false;
    }

    /**
     * 检测追问的意图
     */
    private IntentResult detectFollowUpIntent(String message, String history) {
        log.debug("检测到追问: {}", message);

        // 从历史中提取最近使用的 Agent
        AgentType lastAgent = extractLastAgentFromHistory(history);

        if (lastAgent != null) {
            // 如果能确定上一个 Agent，继续使用它
            Intent followUpIntent = mapAgentToFollowUpIntent(lastAgent);

            return new IntentResult(
                followUpIntent,
                0.85,
                Collections.singletonList(lastAgent),
                Map.of("isFollowUp", true, "originalAgent", lastAgent.getCode()),
                "追问检测"
            );
        }

        // 无法确定时，使用 LLM 增强识别
        if (llmEnabled && chatModel != null) {
            try {
                IntentResult llmResult = detectByLLMWithContext(message, history);
                if (llmResult != null) {
                    llmResult.getExtractedParams().put("isFollowUp", true);
                    return llmResult;
                }
            } catch (Exception e) {
                log.warn("LLM 追问识别失败: {}", e.getMessage());
            }
        }

        // 默认返回通用对话
        return new IntentResult(Intent.CHAT, 0.5, Collections.singletonList(AgentType.ROUTER))
                .withParam("isFollowUp", true);
    }

    /**
     * 从历史中提取最后使用的 Agent
     */
    private AgentType extractLastAgentFromHistory(String history) {
        if (history == null || history.isEmpty()) {
            return null;
        }

        // 检查历史中的关键词来判断
        String lowerHistory = history.toLowerCase();

        if (lowerHistory.contains("供应商") || lowerHistory.contains("毛利") ||
            lowerHistory.contains("药材") || lowerHistory.contains("销售排名")) {
            return AgentType.VENDOR;
        }
        if (lowerHistory.contains("凭证") || lowerHistory.contains("分录")) {
            return AgentType.VOUCHER;
        }
        if (lowerHistory.contains("报表") || lowerHistory.contains("资产负债表") ||
            lowerHistory.contains("利润表")) {
            return AgentType.REPORT;
        }
        if (lowerHistory.contains("税") || lowerHistory.contains("增值税")) {
            return AgentType.TAX;
        }
        if (lowerHistory.contains("审计") || lowerHistory.contains("合规")) {
            return AgentType.AUDIT;
        }
        if (lowerHistory.contains("查询") || lowerHistory.contains("余额") ||
            lowerHistory.contains("明细")) {
            return AgentType.QUERY;
        }

        return null;
    }

    /**
     * 将 Agent 映射到追问意图
     */
    private Intent mapAgentToFollowUpIntent(AgentType agentType) {
        return switch (agentType) {
            case VOUCHER -> Intent.VOUCHER_QUERY;
            case REPORT -> Intent.REPORT_ANALYSIS;
            case TAX -> Intent.TAX_CALCULATE;
            case QUERY -> Intent.ACCOUNT_QUERY;
            case AUDIT -> Intent.AUDIT;
            case VENDOR -> Intent.VENDOR_ANALYSIS;
            default -> Intent.CHAT;
        };
    }

    /**
     * 通过 LLM 检测意图（带上下文）
     */
    private IntentResult detectByLLMWithContext(String message, String history) {
        String prompt = buildIntentDetectionPromptWithContext(message, history);

        try {
            String response = ChatClient.create(chatModel).prompt().user(prompt).call().content();
            return parseLLMResponse(response);
        } catch (Exception e) {
            log.error("LLM 意图识别异常", e);
            return null;
        }
    }

    /**
     * 预处理消息（替换同义词）
     */
    private String preprocessMessage(String message) {
        String result = message;
        for (Map.Entry<String, String> entry : SYNONYMS.entrySet()) {
            if (result.contains(entry.getKey())) {
                result = result.replace(entry.getKey(), entry.getValue());
            }
        }
        return result;
    }

    /**
     * 检查是否为否定句
     */
    private boolean isNegationSentence(String message) {
        for (String negation : NEGATION_WORDS) {
            if (message.contains(negation)) {
                // 检查否定词后面是否跟着意图关键词
                int negIndex = message.indexOf(negation);
                String afterNeg = message.substring(negIndex + negation.length());
                for (List<String> keywords : INTENT_KEYWORDS.values()) {
                    for (String keyword : keywords) {
                        if (afterNeg.contains(keyword)) {
                            return true;
                        }
                    }
                }
            }
        }
        return false;
    }

    /**
     * 通过关键词检测意图
     */
    private IntentResult detectByKeywords(String lowerMsg) {
        Intent bestMatch = null;
        int bestScore = 0;
        List<AgentType> agents = new ArrayList<>();

        for (Map.Entry<Intent, List<String>> entry : INTENT_KEYWORDS.entrySet()) {
            Intent intent = entry.getKey();
            List<String> keywords = entry.getValue();

            int matchCount = 0;
            for (String keyword : keywords) {
                if (lowerMsg.contains(keyword.toLowerCase())) {
                    matchCount++;
                }
            }

            if (matchCount > bestScore) {
                bestScore = matchCount;
                bestMatch = intent;
                agents.clear();
                agents.add(intent.getDefaultAgent());
            } else if (matchCount == bestScore && matchCount > 0) {
                if (!agents.contains(intent.getDefaultAgent())) {
                    agents.add(intent.getDefaultAgent());
                }
            }
        }

        if (bestMatch != null && bestScore > 0) {
            double confidence = Math.min(0.5 + (bestScore * 0.15), 0.95);
            return new IntentResult(
                    bestMatch,
                    confidence,
                    agents,
                    Map.of("matchCount", bestScore, "method", "keyword"),
                    "关键词匹配"
            );
        }

        return new IntentResult(Intent.CHAT, 0.3, Collections.singletonList(AgentType.ROUTER));
    }

    /**
     * 通过 LLM 检测意图
     */
    private IntentResult detectByLLM(String message) {
        String prompt = buildIntentDetectionPrompt(message);

        try {
            String response = ChatClient.create(chatModel).prompt().user(prompt).call().content();
            return parseLLMResponse(response);
        } catch (Exception e) {
            log.error("LLM 意图识别异常", e);
            return null;
        }
    }

    /**
     * 构建意图识别 Prompt（包含 Few-Shot 示例）
     */
    private String buildIntentDetectionPrompt(String message) {
        return """
            分析以下用户消息的意图，并以JSON格式返回结果。

            用户消息：%s

            ## 可用意图类型
            - VOUCHER_GENERATE: 凭证生成、记账、分录
            - VOUCHER_AUDIT: 凭证审核、复核
            - VOUCHER_QUERY: 凭证查询
            - REPORT_GENERATE: 报表生成、资产负债表、利润表、现金流量表
            - REPORT_ANALYSIS: 报表分析、财务分析
            - TAX_CALCULATE: 税费计算、增值税、企业所得税
            - TAX_RISK: 税务风险、合规检查
            - ACCOUNT_QUERY: 账务查询、余额查询
            - DATA_ANALYSIS: 数据分析、趋势分析
            - AUDIT: 合规审计、内审
            - RISK_WARNING: 风险预警、异常检测
            - VENDOR_ANALYSIS: 供应商分析、销售分析
            - CHAT: 通用对话、其他

            ## 可用Agent类型
            - voucher: 凭证专家（小证）- 凭证生成、分录处理
            - report: 报表专家（小表）- 报表编制、财务分析
            - tax: 税务专家（小税）- 税费计算、税务筹划
            - query: 查询专家（小查）- 账务查询、数据分析
            - audit: 审计专家（小审）- 合规审计、风险识别
            - vendor: 供应商分析专家（小供）- 供应商分析、成本分析

            ## Few-Shot 示例

            示例1:
            用户消息: "帮我生成一张收到投资款100万的凭证"
            输出: {"intent":"VOUCHER_GENERATE","confidence":0.95,"agents":["voucher"],"reason":"用户明确要求生成凭证","entities":{"amount":"100万","业务类型":"收到投资款"}}

            示例2:
            用户消息: "查一下银行存款还有多少钱"
            输出: {"intent":"ACCOUNT_QUERY","confidence":0.9,"agents":["query"],"reason":"用户要查询账户余额","entities":{"account":"银行存款"}}

            示例3:
            用户消息: "生成资产负债表并分析一下财务状况"
            输出: {"intent":"MULTI_COLLABORATION","confidence":0.92,"agents":["report","tax"],"reason":"需要生成报表并进行分析，涉及多个Agent","entities":{"report_type":"资产负债表"}}

            示例4:
            用户消息: "这个月要交多少增值税"
            输出: {"intent":"TAX_CALCULATE","confidence":0.9,"agents":["tax"],"reason":"用户询问税费计算","entities":{"tax_type":"增值税"}}

            示例5:
            用户消息: "分析一下供应商A的销售情况"
            输出: {"intent":"VENDOR_ANALYSIS","confidence":0.88,"agents":["vendor"],"reason":"用户要求分析供应商","entities":{"vendor":"供应商A"}}

            ## 请输出结果（仅JSON，不要包含```json标记）
            """.formatted(message);
    }

    /**
     * 构建带上下文的意图识别 Prompt
     */
    private String buildIntentDetectionPromptWithContext(String message, String history) {
        String historySection = history != null && !history.isEmpty() 
            ? "\n## 对话历史\n" + history + "\n" 
            : "";

        return """
            分析以下用户消息的意图，并考虑对话历史的上下文。

            %s
            ## 当前用户消息
            %s

            ## 可用意图类型
            - VOUCHER_GENERATE: 凭证生成、记账、分录
            - VOUCHER_AUDIT: 凭证审核、复核
            - VOUCHER_QUERY: 凭证查询
            - REPORT_GENERATE: 报表生成、资产负债表、利润表、现金流量表
            - REPORT_ANALYSIS: 报表分析、财务分析
            - TAX_CALCULATE: 税费计算、增值税、企业所得税
            - TAX_RISK: 税务风险、合规检查
            - ACCOUNT_QUERY: 账务查询、余额查询
            - DATA_ANALYSIS: 数据分析、趋势分析
            - AUDIT: 合规审计、内审
            - RISK_WARNING: 风险预警、异常检测
            - VENDOR_ANALYSIS: 供应商分析、销售分析、毛利分析
            - CHAT: 通用对话、其他

            ## 可用Agent类型
            - voucher: 凭证专家（小证）
            - report: 报表专家（小表）
            - tax: 税务专家（小税）
            - query: 查询专家（小查）
            - audit: 审计专家（小审）
            - vendor: 供应商分析专家（小供）

            ## 追问处理示例

            示例1:
            对话历史: 用户问"分析2月份供应商毛利情况"，AI回答"发现17家供应商毛利异常..."
            当前消息: "哪17家"
            输出: {"intent":"VENDOR_ANALYSIS","confidence":0.9,"agents":["vendor"],"reason":"用户追问毛利异常的供应商列表，是供应商分析的延续","entities":{"is_follow_up":true,"query_type":"异常列表"}}

            示例2:
            对话历史: 用户问"生成凭证"，AI生成凭证并返回凭证号
            当前消息: "审核一下"
            输出: {"intent":"AUDIT","confidence":0.88,"agents":["audit"],"reason":"用户要求审核刚才生成的凭证","entities":{"is_follow_up":true}}

            示例3:
            对话历史: 用户问"查询银行存款余额"，AI返回余额
            当前消息: "上月是多少"
            输出: {"intent":"ACCOUNT_QUERY","confidence":0.85,"agents":["query"],"reason":"追问上个月数据，继续查询","entities":{"is_follow_up":true,"period":"上月"}}

            ## 请输出结果（仅JSON，不要包含```json标记）
            """.formatted(historySection, message);
    }

    /**
     * 解析 LLM 响应（使用 Jackson）
     */
    private IntentResult parseLLMResponse(String response) {
        try {
            // 清理响应
            String json = cleanJsonResponse(response);

            // 使用 Jackson 解析
            LLMIntentResponse llmResponse = objectMapper.readValue(json, LLMIntentResponse.class);

            // 解析意图
            Intent intent = Intent.CHAT;
            try {
                intent = Intent.valueOf(llmResponse.getIntent());
            } catch (IllegalArgumentException e) {
                log.debug("未知意图类型: {}", llmResponse.getIntent());
            }

            // 解析 agents
            List<AgentType> agents = new ArrayList<>();
            if (llmResponse.getAgents() != null) {
                for (String agent : llmResponse.getAgents()) {
                    AgentType type = AgentType.fromCode(agent.trim());
                    if (type != null && !agents.contains(type)) {
                        agents.add(type);
                    }
                }
            }

            if (agents.isEmpty()) {
                agents.add(intent.getDefaultAgent());
            }

            Map<String, Object> params = new HashMap<>();
            params.put("method", "llm");
            if (llmResponse.getEntities() != null) {
                params.put("entities", llmResponse.getEntities());
            }

            IntentResult result = new IntentResult(
                intent,
                llmResponse.getConfidence(),
                agents,
                params,
                llmResponse.getReason()
            );
            result.setEntities(llmResponse.getEntities());

            return result;

        } catch (Exception e) {
            log.error("解析 LLM 响应失败: {}", response, e);
            return null;
        }
    }

    /**
     * 清理 JSON 响应
     */
    private String cleanJsonResponse(String response) {
        String json = response.trim();

        // 移除 markdown 代码块标记
        if (json.startsWith("```json")) {
            json = json.substring(7);
        } else if (json.startsWith("```")) {
            json = json.substring(3);
        }

        if (json.endsWith("```")) {
            json = json.substring(0, json.length() - 3);
        }

        return json.trim();
    }

    /**
     * 检测复合意图
     */
    private List<Intent> detectCompoundIntent(String lowerMsg) {
        List<Intent> detected = new ArrayList<>();

        for (String[] pattern : COMPOUND_INTENTS) {
            boolean allMatch = true;
            for (String keyword : pattern) {
                if (!lowerMsg.contains(keyword)) {
                    allMatch = false;
                    break;
                }
            }

            if (allMatch) {
                if (containsAny(lowerMsg, "凭证", "分录", "记账")) {
                    detected.add(Intent.VOUCHER_GENERATE);
                }
                if (containsAny(lowerMsg, "审核", "检查", "合规")) {
                    detected.add(Intent.AUDIT);
                }
                if (containsAny(lowerMsg, "报表", "资产负债表", "利润表")) {
                    detected.add(Intent.REPORT_GENERATE);
                }
                if (containsAny(lowerMsg, "税", "税费")) {
                    detected.add(Intent.TAX_CALCULATE);
                }
                if (containsAny(lowerMsg, "分析") && !detected.contains(Intent.DATA_ANALYSIS)) {
                    detected.add(Intent.DATA_ANALYSIS);
                }
                break;
            }
        }

        return detected;
    }

    private boolean containsAny(String text, String... keywords) {
        for (String keyword : keywords) {
            if (text.contains(keyword)) {
                return true;
            }
        }
        return false;
    }

    /**
     * 判断是否需要多 Agent 协作
     */
    public boolean requiresMultiAgent(IntentResult intentResult) {
        if (intentResult == null) {
            return false;
        }
        if (intentResult.getRecommendedAgents().size() > 1) {
            return true;
        }
        Object compoundIntents = intentResult.getExtractedParams().get("compoundIntents");
        return compoundIntents != null;
    }
}
