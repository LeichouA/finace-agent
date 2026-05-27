# 业财一体智能体平台

基于 Spring Boot 3 + LangChain4j 构建的财务核算智能体，支持自然语言生成凭证、账务查询、报表生成等功能。

## 技术栈

| 组件 | 技术 |
|------|------|
| 后端框架 | Spring Boot 3.2 |
| 智能体框架 | LangChain4j 0.35 |
| 工作流引擎 | Spring StateMachine 3.2 |
| 大模型 | 通义千问 / OpenAI / 火山方舟 |
| 数据库 | MySQL 8.0 |
| ORM | MyBatis Plus |
| 向量存储 | InMemory (可扩展Milvus) |
| 缓存 | Redis (可选) |

## 项目结构

```
finance-agent/
├── finance-agent-common/     # 公共模块：工具类、异常处理
├── finance-agent-api/        # API模块：DTO、VO定义
├── finance-agent-core/       # 核心模块：Agent接口、AI配置、RAG知识库、工作流引擎
├── finance-agent-service/    # 业务模块：凭证服务、工具类、Agent服务、工作流服务
├── finance-agent-web/        # Web模块：Controller、启动类
└── docs/
    ├── sql/                  # 数据库脚本
    └── design/               # 设计文档
```

## 核心特性

### 多Agent协作系统

| Agent | 名称 | 专长 |
|-------|------|------|
| VoucherAgent | 小证 | 凭证生成、分录处理、记账 |
| ReportAgent | 小表 | 报表编制、财务分析 |
| TaxAgent | 小税 | 税费计算、税务筹划、风险预警 |
| QueryAgent | 小查 | 账务查询、数据分析 |
| AuditAgent | 小审 | 合规审计、风险识别 |
| VendorAnalysisAgent | 小供 | 供应商销售分析、成本毛利分析 |

### Agentic Workflow (新增)

基于 Spring StateMachine 实现的工作流引擎，支持：

- **任务拆解**: 复杂任务自动分解为多步骤执行
- **状态管理**: 每步执行结果持久化
- **条件分支**: 根据结果走不同路径
- **人工介入**: 支持澄清、审批等人工操作
- **错误重试**: 失败步骤自动/手动重试
- **Redis持久化**: 支持分布式部署

## 快速开始

### 1. 环境准备

- JDK 17+
- Gradle 8.0+
- MySQL 8.0+
- Redis (可选，用于工作流持久化)

### 2. 初始化数据库

```bash
mysql -u root -p < docs/sql/init.sql
```

### 3. 配置大模型API

编辑 `finance-agent-web/src/main/resources/application.yml`:

```yaml
ai:
  # 火山引擎方舟大模型（推荐）
  ark:
    enabled: true
    api-key: your-ark-api-key
    model-name: your-endpoint-id

  # 通义千问（备选）
  dashscope:
    api-key: your-dashscope-api-key
    model-name: qwen-plus
```

### 4. 编译项目

```bash
cd finance-agent
./gradlew clean build -x test
```

### 5. 启动项目

```bash
cd finance-agent-web
../gradlew bootRun
```

### 6. 访问应用

- API文档: http://localhost:7896/doc.html

## 核心功能

### 1. 智能凭证生成

```bash
curl -X POST http://localhost:7896/api/voucher/smart-create \
  -H "Content-Type: application/json" \
  -d '{
    "description": "今天收到张三投资款100万，存入银行",
    "period": "2024-01"
  }'
```

### 2. AI对话

```bash
curl -X POST http://localhost:7896/api/chat \
  -H "Content-Type: application/json" \
  -d '{
    "message": "帮我生成一张收到投资款100万的凭证"
  }'
```

### 3. Agentic Workflow 凭证生成 (新)

```bash
# 启动工作流
curl -X POST http://localhost:7896/api/workflow/voucher/start \
  -H "Content-Type: application/json" \
  -d '{
    "sessionId": "session-001",
    "userInput": "今天收到张三投资款100万"
  }'

# 查询工作流状态
curl http://localhost:7896/api/workflow/{workflowId}/status

# 用户澄清（如果需要）
curl -X POST http://localhost:7896/api/workflow/{workflowId}/clarify \
  -H "Content-Type: application/json" \
  -d '{"answer": "金额是50万，来源是张三"}'

# 审批（大额凭证需要）
curl -X POST http://localhost:7896/api/workflow/{workflowId}/approve \
  -H "Content-Type: application/json" \
  -d '{
    "approver": "财务主管",
    "comment": "审核通过",
    "approved": true
  }'
```

## 工作流状态流转

```
凭证生成工作流:

  ┌─────────┐    START    ┌──────────────┐
  │   INIT  │────────────→│ PARSING_INTENT │
  └─────────┘             └──────┬───────┘
                                 │
                    ┌────────────┼────────────┐
                    ↓            ↓            ↓
            ┌───────────┐ ┌─────────────┐ ┌──────────────┐
            │ AWAIT_    │ │ EXTRACTING_ │ │ MATCHING_    │
            │ CLARIFY   │ │ ENTITIES    │ │ TEMPLATE     │
            └─────┬─────┘ └──────┬──────┘ └──────┬───────┘
                  │              │               │
                  └──────────────┼───────────────┘
                                 ↓
                        ┌────────────────┐
                        │ GENERATING_    │
                        │ ENTRIES        │
                        └───────┬────────┘
                                │
                                ↓
                        ┌────────────────┐
                        │ VALIDATING_    │
                        │ BALANCE        │
                        └───────┬────────┘
                                │
                    ┌───────────┼───────────┐
                    ↓           ↓           ↓
            ┌───────────┐ ┌──────────┐ ┌───────────┐
            │ SAVING    │ │ AUTO_    │ │ AWAIT_    │
            │           │ │ CORRECTING│ │ APPROVAL  │
            └─────┬─────┘ └────┬─────┘ └─────┬─────┘
                  │            │            │
                  └────────────┼────────────┘
                               ↓
                       ┌───────────────┐
                       │  COMPLETED    │
                       └───────────────┘
```

## 预置凭证模板

| 模板名称 | 借方科目 | 贷方科目 | 触发关键词 |
|---------|---------|---------|-----------|
| 收到投资款 | 银行存款 | 实收资本 | 投资、注资、出资 |
| 销售收款 | 银行存款 | 主营业务收入+税 | 销售、收款、开票 |
| 采购付款 | 原材料+税 | 银行存款 | 采购、付款、进货 |
| 报销费用 | 管理费用 | 库存现金 | 报销、费用 |
| 工资发放 | 应付职工薪酬 | 银行存款 | 工资、发放 |

## 扩展开发

### 添加新的Agent

```java
// 1. 定义Agent接口
public interface NewAgent {
    @SystemMessage("你是XX专家...")
    String handle(@MemoryId String sessionId, @UserMessage String request);
}

// 2. 创建工具类
@Component
public class NewTools {
    @Tool("工具描述")
    public String yourTool(String param) { ... }
}

// 3. 在 MultiAgentService 中注册
newAgent = AiServices.builder(NewAgent.class)
    .chatLanguageModel(chatLanguageModel)
    .tools(newTools)
    .build();
```

### 添加工作流状态

```java
// 1. 在 WorkflowState 中添加状态
MY_NEW_STATE("新状态", "状态描述"),

// 2. 在 WorkflowEvent 中添加事件
MY_NEW_EVENT("新事件", "事件描述"),

// 3. 在状态机配置中添加转换
.withExternal()
    .source(WorkflowState.PREV_STATE)
    .target(WorkflowState.MY_NEW_STATE)
    .event(WorkflowEvent.MY_NEW_EVENT)
```

## 注意事项

1. **API Key安全**: 生产环境请通过环境变量或配置中心管理API密钥
2. **数据隔离**: 多租户场景需增加租户ID字段和权限控制
3. **审计日志**: 建议记录AI生成的凭证操作日志
4. **人工审核**: 重要凭证建议增加人工审核流程
5. **Redis配置**: 生产环境建议启用Redis持久化工作流状态

## License

MIT
