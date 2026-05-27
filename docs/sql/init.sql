-- 创建数据库
CREATE DATABASE IF NOT EXISTS finance_agent DEFAULT CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;

USE finance_agent;

-- 会计科目表
CREATE TABLE IF NOT EXISTS fa_account (
    id BIGINT AUTO_INCREMENT PRIMARY KEY COMMENT '主键',
    code VARCHAR(20) NOT NULL COMMENT '科目编码',
    name VARCHAR(100) NOT NULL COMMENT '科目名称',
    parent_id BIGINT DEFAULT NULL COMMENT '父科目ID',
    category VARCHAR(20) NOT NULL COMMENT '科目类别：asset-资产, liability-负债, equity-权益, income-收入, expense-费用',
    level INT NOT NULL DEFAULT 1 COMMENT '科目级别：1-5',
    balance_direction VARCHAR(10) NOT NULL DEFAULT 'debit' COMMENT '余额方向：debit-借方, credit-贷方',
    is_leaf TINYINT(1) NOT NULL DEFAULT 1 COMMENT '是否末级科目',
    enabled TINYINT(1) NOT NULL DEFAULT 1 COMMENT '是否启用',
    auxiliary_types VARCHAR(100) DEFAULT NULL COMMENT '辅助核算类型',
    create_time DATETIME DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    update_time DATETIME DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    UNIQUE KEY uk_code (code),
    KEY idx_parent_id (parent_id),
    KEY idx_category (category)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='会计科目表';

-- 凭证表
CREATE TABLE IF NOT EXISTS fa_voucher (
    id BIGINT AUTO_INCREMENT PRIMARY KEY COMMENT '主键',
    voucher_no VARCHAR(20) NOT NULL COMMENT '凭证号',
    voucher_date DATE NOT NULL COMMENT '凭证日期',
    period VARCHAR(7) NOT NULL COMMENT '会计期间',
    source_type VARCHAR(20) NOT NULL DEFAULT 'manual' COMMENT '凭证来源',
    status VARCHAR(20) NOT NULL DEFAULT 'draft' COMMENT '状态',
    attachment_count INT DEFAULT 0 COMMENT '附件数量',
    remark VARCHAR(500) DEFAULT NULL COMMENT '备注',
    debit_total DECIMAL(18,2) DEFAULT 0.00 COMMENT '借方合计',
    credit_total DECIMAL(18,2) DEFAULT 0.00 COMMENT '贷方合计',
    create_by VARCHAR(50) DEFAULT NULL COMMENT '创建人',
    create_time DATETIME DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    update_time DATETIME DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    KEY idx_voucher_no (voucher_no),
    KEY idx_period (period),
    KEY idx_voucher_date (voucher_date),
    KEY idx_status (status)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='会计凭证表';

-- 凭证分录表
CREATE TABLE IF NOT EXISTS fa_voucher_entry (
    id BIGINT AUTO_INCREMENT PRIMARY KEY COMMENT '主键',
    voucher_id BIGINT NOT NULL COMMENT '凭证ID',
    account_id BIGINT NOT NULL COMMENT '科目ID',
    account_code VARCHAR(20) NOT NULL COMMENT '科目编码',
    summary VARCHAR(200) DEFAULT NULL COMMENT '摘要',
    debit DECIMAL(18,2) DEFAULT 0.00 COMMENT '借方金额',
    credit DECIMAL(18,2) DEFAULT 0.00 COMMENT '贷方金额',
    auxiliary TEXT DEFAULT NULL COMMENT '辅助核算信息(JSON)',
    line_no INT DEFAULT 1 COMMENT '行号',
    create_time DATETIME DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    KEY idx_voucher_id (voucher_id),
    KEY idx_account_id (account_id),
    KEY idx_account_code (account_code)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='凭证分录表';

-- 科目余额表
CREATE TABLE IF NOT EXISTS fa_account_balance (
    id BIGINT AUTO_INCREMENT PRIMARY KEY COMMENT '主键',
    account_id BIGINT NOT NULL COMMENT '科目ID',
    account_code VARCHAR(20) NOT NULL COMMENT '科目编码',
    period VARCHAR(7) NOT NULL COMMENT '会计期间',
    opening_balance DECIMAL(18,2) DEFAULT 0.00 COMMENT '期初余额',
    period_debit DECIMAL(18,2) DEFAULT 0.00 COMMENT '本期借方发生额',
    period_credit DECIMAL(18,2) DEFAULT 0.00 COMMENT '本期贷方发生额',
    closing_balance DECIMAL(18,2) DEFAULT 0.00 COMMENT '期末余额',
    create_time DATETIME DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    update_time DATETIME DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    UNIQUE KEY uk_account_period (account_code, period),
    KEY idx_period (period)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='科目余额表';

-- 会话记录表(用于AI对话记忆)
CREATE TABLE IF NOT EXISTS fa_conversation (
    id BIGINT AUTO_INCREMENT PRIMARY KEY COMMENT '主键',
    conversation_id VARCHAR(50) NOT NULL COMMENT '会话ID',
    user_id VARCHAR(50) DEFAULT NULL COMMENT '用户ID',
    title VARCHAR(200) DEFAULT NULL COMMENT '会话标题',
    message_count INT DEFAULT 0 COMMENT '消息数量',
    last_message TEXT DEFAULT NULL COMMENT '最后一条消息',
    create_time DATETIME DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    update_time DATETIME DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    KEY idx_conversation_id (conversation_id),
    KEY idx_user_id (user_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='会话记录表';

-- 会话消息表
CREATE TABLE IF NOT EXISTS fa_conversation_message (
    id BIGINT AUTO_INCREMENT PRIMARY KEY COMMENT '主键',
    conversation_id VARCHAR(50) NOT NULL COMMENT '会话ID',
    role VARCHAR(20) NOT NULL COMMENT '角色：user-用户, assistant-助手, system-系统',
    content TEXT NOT NULL COMMENT '消息内容',
    intent_type VARCHAR(50) DEFAULT NULL COMMENT '意图类型',
    tool_name VARCHAR(100) DEFAULT NULL COMMENT '调用的工具名称',
    tool_args TEXT DEFAULT NULL COMMENT '工具参数(JSON)',
    tool_result TEXT DEFAULT NULL COMMENT '工具执行结果(JSON)',
    create_time DATETIME DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    KEY idx_conversation_id (conversation_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='会话消息表';

-- 初始化科目数据(常用科目)
INSERT INTO fa_account (code, name, parent_id, category, level, balance_direction, is_leaf) VALUES
-- 资产类
('1001', '库存现金', NULL, 'asset', 1, 'debit', 1),
('1002', '银行存款', NULL, 'asset', 1, 'debit', 1),
('1012', '其他货币资金', NULL, 'asset', 1, 'debit', 1),
('1101', '交易性金融资产', NULL, 'asset', 1, 'debit', 1),
('1121', '应收票据', NULL, 'asset', 1, 'debit', 1),
('1122', '应收账款', NULL, 'asset', 1, 'debit', 1),
('1123', '预付账款', NULL, 'asset', 1, 'debit', 1),
('1221', '其他应收款', NULL, 'asset', 1, 'debit', 1),
('1401', '材料采购', NULL, 'asset', 1, 'debit', 1),
('1403', '原材料', NULL, 'asset', 1, 'debit', 1),
('1405', '库存商品', NULL, 'asset', 1, 'debit', 1),
('1601', '固定资产', NULL, 'asset', 1, 'debit', 1),
('1602', '累计折旧', NULL, 'asset', 1, 'credit', 1),
('1701', '无形资产', NULL, 'asset', 1, 'debit', 1),
-- 负债类
('2001', '短期借款', NULL, 'liability', 1, 'credit', 1),
('2201', '应付票据', NULL, 'liability', 1, 'credit', 1),
('2202', '应付账款', NULL, 'liability', 1, 'credit', 1),
('2203', '预收账款', NULL, 'liability', 1, 'credit', 1),
('2211', '应付职工薪酬', NULL, 'liability', 1, 'credit', 1),
('2221', '应交税费', NULL, 'liability', 1, 'credit', 1),
('2231', '应付利息', NULL, 'liability', 1, 'credit', 1),
('2241', '其他应付款', NULL, 'liability', 1, 'credit', 1),
('2501', '长期借款', NULL, 'liability', 1, 'credit', 1),
-- 权益类
('4001', '实收资本', NULL, 'equity', 1, 'credit', 1),
('4002', '资本公积', NULL, 'equity', 1, 'credit', 1),
('4101', '盈余公积', NULL, 'equity', 1, 'credit', 1),
('4103', '本年利润', NULL, 'equity', 1, 'credit', 1),
('4104', '利润分配', NULL, 'equity', 1, 'credit', 1),
-- 成本类
('5001', '生产成本', NULL, 'expense', 1, 'debit', 1),
('5101', '制造费用', NULL, 'expense', 1, 'debit', 1),
('5201', '劳务成本', NULL, 'expense', 1, 'debit', 1),
-- 损益类
('6001', '主营业务收入', NULL, 'income', 1, 'credit', 1),
('6051', '其他业务收入', NULL, 'income', 1, 'credit', 1),
('6111', '投资收益', NULL, 'income', 1, 'credit', 1),
('6301', '营业外收入', NULL, 'income', 1, 'credit', 1),
('6401', '主营业务成本', NULL, 'expense', 1, 'debit', 1),
('6402', '其他业务成本', NULL, 'expense', 1, 'debit', 1),
('6403', '税金及附加', NULL, 'expense', 1, 'debit', 1),
('6601', '销售费用', NULL, 'expense', 1, 'debit', 1),
('6602', '管理费用', NULL, 'expense', 1, 'debit', 1),
('6603', '财务费用', NULL, 'expense', 1, 'debit', 1),
('6711', '营业外支出', NULL, 'expense', 1, 'debit', 1),
('6801', '所得税费用', NULL, 'expense', 1, 'debit', 1);
