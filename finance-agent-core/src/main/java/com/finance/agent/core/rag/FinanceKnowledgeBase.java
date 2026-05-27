package com.finance.agent.core.rag;

import jakarta.annotation.PostConstruct;
import lombok.extern.slf4j.Slf4j;
import org.springframework.ai.document.Document;
import org.springframework.ai.vectorstore.SearchRequest;
import org.springframework.ai.vectorstore.VectorStore;
import org.springframework.ai.embedding.EmbeddingModel;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * 财务知识库 (Spring AI 版本)
 *
 * 使用RAG技术，为AI提供财务专业知识支撑
 * 数据存储在Milvus向量数据库中（可选）
 * 基于 Spring AI 的 VectorStore 替代 LangChain4j 的 EmbeddingStore
 */
@Slf4j
@Component
public class FinanceKnowledgeBase {

    private final EmbeddingModel embeddingModel;
    private final VectorStore vectorStore;

    /**
     * 构造函数，Embedding 组件可选
     */
    @Autowired
    public FinanceKnowledgeBase(
            @Autowired(required = false) EmbeddingModel embeddingModel,
            @Autowired(required = false) VectorStore vectorStore) {
        this.embeddingModel = embeddingModel;
        this.vectorStore = vectorStore;
    }

    /**
     * 是否已启用 RAG 功能
     */
    public boolean isEnabled() {
        return embeddingModel != null && vectorStore != null;
    }

    @PostConstruct
    public void init() {
        if (isEnabled()) {
            log.info("开始初始化财务知识库（RAG模式）...");
//            initKnowledge();
            log.info("财务知识库初始化完成");
        } else {
            log.info("财务知识库未启用（缺少 Embedding 配置）");
        }
    }

    /**
     * 初始化知识库内容
     */
    private void initKnowledge() {
        // 1. 会计准则知识
        addSegment("accounting_rules", """
            ## 借贷记账法规则
            
            借贷记账法是以"借"、"贷"为记账符号，对每项经济业务都以相等的金额在两个或两个以上有关账户中相互联系地进行登记的一种复式记账法。
            
            ### 基本规则
            1. 资产类账户：借方登记增加额，贷方登记减少额，余额一般在借方
            2. 负债类账户：贷方登记增加额，借方登记减少额，余额一般在贷方
            3. 所有者权益类账户：贷方登记增加额，借方登记减少额，余额一般在贷方
            4. 成本类账户：借方登记增加额，贷方登记减少额，余额一般在借方
            5. 损益类账户：
               - 收入类：贷方登记增加额，借方登记减少额，期末无余额
               - 费用类：借方登记增加额，贷方登记减少额，期末无余额
            
            ### 借贷平衡原则
            每笔业务的借方金额合计必须等于贷方金额合计。
            """);

        // 2. 常见业务凭证模板
        addSegment("voucher_templates", """
            ## 常见业务凭证模板
            
            ### 1. 收到投资款
            借：银行存款
            贷：实收资本
            
            ### 2. 销售商品收款（含税）
            借：银行存款
            贷：主营业务收入
            贷：应交税费-应交增值税(销项税额)
            
            ### 3. 采购材料付款（含税）
            借：原材料
            借：应交税费-应交增值税(进项税额)
            贷：银行存款
            
            ### 4. 报销费用
            借：管理费用/销售费用
            贷：库存现金/银行存款
            
            ### 5. 计提折旧
            借：管理费用-折旧费
            贷：累计折旧
            
            ### 6. 发放工资
            借：应付职工薪酬
            贷：银行存款
            
            ### 7. 银行借款
            借：银行存款
            贷：短期借款/长期借款
            
            ### 8. 归还借款
            借：短期借款/长期借款
            贷：银行存款
            """);

        // 3. 税务知识
        addSegment("tax_knowledge", """
            ## 常见税费计算
            
            ### 增值税
            - 一般纳税人：销项税额 - 进项税额 = 应交增值税
            - 基本税率：13%（销售货物、加工修理修配劳务）
            - 低税率：9%（农产品、图书等）
            - 小规模纳税人：征收率3%（月销售额10万以下免征）
            
            ### 企业所得税
            - 标准税率：25%
            - 小微企业优惠：年应纳税所得额不超过300万元的部分，减按25%计入应纳税所得额，按20%税率缴纳（实际税负5%）
            - 高新技术企业：15%
            
            ### 个人所得税
            - 工资薪金：3%-45%超额累进税率
            - 起征点：5000元/月
            """);

        // 4. 科目体系
        addSegment("account_system", """
            ## 常用会计科目
            
            ### 资产类
            1001 库存现金 - 核算企业的库存现金
            1002 银行存款 - 核算企业存入银行的各种存款
            1012 其他货币资金 - 核算企业的银行汇票存款、银行本票存款等
            1101 交易性金融资产 - 核算企业为交易目的持有的金融资产
            1121 应收票据 - 核算企业因销售商品、提供劳务等收到的商业汇票
            1122 应收账款 - 核算企业因销售商品、提供劳务等经营活动应收取的款项
            1123 预付账款 - 核算企业按照合同规定预付的款项
            1221 其他应收款 - 核算企业除应收票据、应收账款等以外的其他各种应收及暂付款项
            1401 材料采购 - 核算企业采用计划成本进行材料日常核算而购入材料的采购成本
            1403 原材料 - 核算企业库存的各种材料
            1405 库存商品 - 核算企业库存的各种商品的实际成本
            1601 固定资产 - 核算企业持有的固定资产原价
            1602 累计折旧 - 核算企业固定资产的累计折旧
            1701 无形资产 - 核算企业持有的无形资产成本
            
            ### 负债类
            2001 短期借款 - 核算企业向银行或其他金融机构等借入的期限在1年以下的各种借款
            2201 应付票据 - 核算企业购买材料、商品和接受劳务供应等而开出、承兑的商业汇票
            2202 应付账款 - 核算企业因购买材料、商品和接受劳务供应等经营活动应支付的款项
            2203 预收账款 - 核算企业按照合同规定预收的款项
            2211 应付职工薪酬 - 核算企业根据有关规定应付给职工的各种薪酬
            2221 应交税费 - 核算企业按照税法等规定计算应交纳的各种税费
            2231 应付利息 - 核算企业按照合同约定应支付的利息
            2241 其他应付款 - 核算企业除应付票据、应付账款等以外的其他各项应付、暂收款项
            2501 长期借款 - 核算企业向银行或其他金融机构借入的期限在1年以上的各项借款
            
            ### 所有者权益类
            4001 实收资本 - 核算企业接受投资者投入的实收资本
            4002 资本公积 - 核算企业收到投资者出资额超出其在注册资本中所占份额的部分
            4101 盈余公积 - 核算企业从净利润中提取的盈余公积
            4103 本年利润 - 核算企业当期实现的净利润或发生的净亏损
            4104 利润分配 - 核算企业利润的分配和历年分配后的结存余额
            
            ### 成本类
            5001 生产成本 - 核算企业进行工业性生产发生的各项生产成本
            5101 制造费用 - 核算企业生产车间为生产产品和提供劳务而发生的各项间接费用
            
            ### 损益类
            6001 主营业务收入 - 核算企业确认的销售商品、提供劳务等主营业务的收入
            6051 其他业务收入 - 核算企业确认的除主营业务活动以外的其他经营活动实现的收入
            6111 投资收益 - 核算企业确认的投资收益或投资损失
            6301 营业外收入 - 核算企业确认的除主营业务活动以外的其他经营活动实现的收入
            6401 主营业务成本 - 核算企业确认销售商品、提供劳务等主营业务收入时应结转的成本
            6402 其他业务成本 - 核算企业确认的除主营业务活动以外的其他经营活动所发生的支出
            6403 税金及附加 - 核算企业经营活动发生的消费税、城市维护建设税、资源税和教育费附加等相关税费
            6601 销售费用 - 核算企业销售商品和材料、提供劳务等过程中发生的各种费用
            6602 管理费用 - 核算企业为组织和管理企业生产经营所发生的管理费用
            6603 财务费用 - 核算企业为筹集生产经营所需资金等而发生的筹资费用
            6711 营业外支出 - 核算企业发生的除主营业务成本以外的其他经营活动所发生的支出
            6801 所得税费用 - 核算企业确认的应从当期利润总额中扣除的所得税费用
            """);

        // 5. 财务报表知识
        addSegment("financial_statements", """
            ## 财务报表编制
            
            ### 资产负债表
            资产负债表是反映企业在某一特定日期财务状况的报表。
            
            资产 = 负债 + 所有者权益
            
            主要项目：
            - 流动资产：货币资金、应收账款、存货等
            - 非流动资产：固定资产、无形资产等
            - 流动负债：短期借款、应付账款等
            - 非流动负债：长期借款等
            - 所有者权益：实收资本、盈余公积、未分配利润等
            
            ### 利润表
            利润表是反映企业在一定会计期间经营成果的报表。
            
            营业收入 - 营业成本 - 税金及附加 - 销售费用 - 管理费用 - 财务费用 = 营业利润
            营业利润 + 营业外收入 - 营业外支出 = 利润总额
            利润总额 - 所得税费用 = 净利润
            
            ### 现金流量表
            现金流量表是反映企业在一定会计期间现金和现金等价物流入和流出的报表。
            
            三大活动：
            1. 经营活动现金流量
            2. 投资活动现金流量
            3. 筹资活动现金流量
            """);

        // 6. 成本核算知识
        addSegment("cost_accounting", """
            ## 成本核算方法
            
            ### 成本构成
            产品成本 = 直接材料 + 直接人工 + 制造费用
            
            ### 成本核算方法
            1. 品种法：以产品品种为成本计算对象
            2. 分批法：以产品批别为成本计算对象
            3. 分步法：以产品生产步骤为成本计算对象
            
            ### 制造费用分配
            制造费用分配率 = 制造费用总额 ÷ 分配标准合计
            某产品应分配制造费用 = 该产品分配标准 × 制造费用分配率
            
            ### 完工产品与在产品成本分配
            常用方法：
            1. 约当产量法
            2. 定额成本法
            3. 定额比例法
            """);
    }

    /**
     * 添加文本段落到知识库
     */
    public void addSegment(String docId, String content) {
        if (!isEnabled()) {
            log.debug("知识库未启用，跳过添加文档: {}", docId);
            return;
        }
        try {
            Document document = new Document(content, Map.of("docId", docId));
            vectorStore.add(List.of(document));
            log.debug("添加文档到知识库: {}", docId);
        } catch (Exception e) {
            log.error("添加文档到知识库失败: {}", docId, e);
        }
    }

    /**
     * 检索相关内容
     */
    public List<String> searchRelevant(String query, int maxResults) {
        if (!isEnabled()) {
            log.debug("知识库未启用，返回空结果");
            return new ArrayList<>();
        }
        try {
            List<Document> results = vectorStore.similaritySearch(
                    SearchRequest.builder()
                            .query(query)
                            .topK(maxResults)
                            .build());

            List<String> contentResults = new ArrayList<>();
            for (Document doc : results) {
                contentResults.add(doc.getText());
            }

            log.debug("检索知识库, query: {}, 结果数: {}", query, contentResults.size());
            return contentResults;
        } catch (Exception e) {
            log.error("检索知识库失败: {}", query, e);
            return new ArrayList<>();
        }
    }
}
