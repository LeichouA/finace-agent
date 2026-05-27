# 凭证智能生成模块设计文档

## 一、模块概述

凭证智能生成是业财一体智能体的核心功能，通过AI理解用户自然语言描述，自动生成符合会计准则的标准凭证。

## 二、核心流程设计

```
┌─────────────────────────────────────────────────────────────────────────┐
│                        凭证智能生成流程                                  │
└─────────────────────────────────────────────────────────────────────────┘

用户输入: "今天收到张三投资款100万，存入银行"
         │
         ▼
┌─────────────────────┐
│   1. 意图识别        │ → 判断是否为生成凭证请求
└─────────────────────┘
         │
         ▼
┌─────────────────────┐
│   2. 实体抽取        │ → 提取：金额=100万, 日期=今天, 业务类型=投资款
└─────────────────────┘
         │
         ▼
┌─────────────────────┐
│   3. 模板匹配        │ → 匹配"收到投资款"凭证模板
│   VoucherTemplate   │   借：银行存款
│   Service           │   贷：实收资本
└─────────────────────┘
         │
         ▼
┌─────────────────────┐
│   4. LLM智能补全     │ → 推断科目明细、辅助核算等
│   (可选)            │
└─────────────────────┘
         │
         ▼
┌─────────────────────┐
│   5. 合规校验        │ → 借贷平衡、科目有效性、金额合理性
│   VoucherValidator  │
└─────────────────────┘
         │
         ▼
┌─────────────────────┐
│   6. 凭证生成        │ → 生成标准凭证数据
│   VoucherService    │
└─────────────────────┘
         │
         ▼
    返回凭证预览
```

## 三、核心组件设计

### 3.1 意图识别器 (IntentRecognizer)

**职责**: 分析用户输入，判断意图类型

**意图类型**:
| 意图类型 | 说明 | 示例 |
|---------|------|------|
| CREATE_VOUCHER | 生成凭证 | "帮我生成一张凭证" |
| QUERY_BALANCE | 查询余额 | "查询银行存款余额" |
| GENERATE_REPORT | 生成报表 | "生成资产负债表" |
| RECONCILE | 对账 | "帮我核对银行流水" |
| ANALYSIS | 财务分析 | "分析本月费用情况" |
| CHAT | 闲聊/咨询 | "什么是借贷记账法" |

### 3.2 实体抽取器 (EntityExtractor)

**职责**: 从自然语言中提取结构化信息

**抽取实体**:
```java
public class VoucherEntity {
    private BigDecimal amount;        // 金额
    private LocalDate date;           // 日期
    private String businessType;      // 业务类型
    private String counterparty;      // 对方单位/人
    private String bankAccount;       // 银行账户
    private String summary;           // 摘要
    private List<String> keywords;    // 关键词
}
```

### 3.3 凭证模板库 (VoucherTemplateRepository)

**职责**: 维护常见业务的凭证模板

**模板结构**:
```java
public class VoucherTemplate {
    private String id;                    // 模板ID
    private String name;                  // 模板名称
    private String businessType;          // 业务类型
    private List<String> keywords;        // 触发关键词
    private List<TemplateEntry> entries;  // 分录模板
    
    @Data
    public static class TemplateEntry {
        private String accountCode;       // 科目编码
        private String direction;         // 方向：debit/credit
        private String amountExpr;        // 金额表达式
        private String summaryTemplate;   // 摘要模板
    }
}
```

**预设模板示例**:

| 业务类型 | 借方科目 | 贷方科目 | 触发关键词 |
|---------|---------|---------|-----------|
| 收到投资款 | 银行存款 | 实收资本 | 投资、注资、股东出资 |
| 销售收款 | 银行存款 | 主营业务收入、应交税费 | 销售、收款、开票 |
| 采购付款 | 原材料/库存商品、应交税费 | 银行存款 | 采购、付款、进货 |
| 报销费用 | 管理费用/销售费用 | 银行存款/库存现金 | 报销、费用、支出 |
| 工资发放 | 应付职工薪酬 | 银行存款 | 工资、发放、薪酬 |
| 借款 | 银行存款 | 短期借款/长期借款 | 借款、贷款 |

### 3.4 合规校验器 (VoucherValidator)

**校验规则**:
1. **借贷平衡校验**: 借方合计 = 贷方合计
2. **科目有效性校验**: 科目编码存在且已启用
3. **金额合理性校验**: 金额 > 0
4. **日期有效性校验**: 凭证日期在当前会计期间内
5. **期间状态校验**: 会计期间未结账

## 四、数据模型

### 4.1 凭证模板表 (fa_voucher_template)

```sql
CREATE TABLE fa_voucher_template (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    name VARCHAR(100) NOT NULL COMMENT '模板名称',
    business_type VARCHAR(50) NOT NULL COMMENT '业务类型',
    keywords VARCHAR(500) COMMENT '触发关键词(JSON数组)',
    template_content TEXT NOT NULL COMMENT '模板内容(JSON)',
    enabled TINYINT DEFAULT 1 COMMENT '是否启用',
    create_time DATETIME DEFAULT CURRENT_TIMESTAMP,
    update_time DATETIME DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP
);
```

### 4.2 模板JSON结构示例

```json
{
  "name": "收到投资款",
  "businessType": "investment",
  "keywords": ["投资", "注资", "股东出资", "注册资本"],
  "entries": [
    {
      "accountCode": "1002",
      "accountName": "银行存款",
      "direction": "debit",
      "amountExpr": "amount",
      "summaryTemplate": "收到{counterparty}投资款"
    },
    {
      "accountCode": "4001",
      "accountName": "实收资本",
      "direction": "credit",
      "amountExpr": "amount",
      "summaryTemplate": "收到{counterparty}投资款"
    }
  ]
}
```

## 五、接口设计

### 5.1 智能生成凭证接口

**请求**:
```http
POST /api/voucher/smart-create
Content-Type: application/json

{
  "description": "今天收到张三投资款100万，存入工商银行",
  "date": "2024-01-15",
  "period": "2024-01"
}
```

**响应**:
```json
{
  "code": 200,
  "data": {
    "voucherNo": "记-2024-01-001",
    "voucherDate": "2024-01-15",
    "period": "2024-01",
    "sourceType": "ai_generated",
    "status": "draft",
    "debitTotal": 1000000.00,
    "creditTotal": 1000000.00,
    "entries": [
      {
        "accountCode": "1002",
        "accountName": "银行存款",
        "debit": 1000000.00,
        "credit": null,
        "summary": "收到张三投资款"
      },
      {
        "accountCode": "4001",
        "accountName": "实收资本",
        "debit": null,
        "credit": 1000000.00,
        "summary": "收到张三投资款"
      }
    ],
    "confidence": 0.95,
    "matchedTemplate": "收到投资款",
    "suggestions": []
  }
}
```

### 5.2 凭证确认保存接口

```http
POST /api/voucher/confirm
Content-Type: application/json

{
  "voucherId": 1,
  "adjustments": []  // 可选的人工调整
}
```

## 六、异常处理

| 异常场景 | 处理方式 |
|---------|---------|
| 无法识别意图 | 返回提示，引导用户重新描述 |
| 金额提取失败 | 请求用户补充金额 |
| 科目匹配失败 | 提供候选科目供用户选择 |
| 借贷不平 | 自动计算差额，提示用户确认 |
| 期间已结账 | 提示用户更换会计期间 |

## 七、扩展性设计

1. **自定义模板**: 用户可添加企业特有的凭证模板
2. **学习优化**: 记录用户的修正行为，优化模板匹配
3. **多语言支持**: 支持中英文混合输入
4. **辅助核算**: 支持客户、供应商、项目等辅助核算维度
