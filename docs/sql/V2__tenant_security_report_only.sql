-- ============================================================================
-- Finance Agent：租户安全边界 + 报表单业务表重建脚本（MySQL 8.0+）
-- ============================================================================
-- 重要说明：
-- 1. 本脚本包含 DROP TABLE，是显式破坏性脚本，只适用于已完成备份并确认可清空
--    旧财务业务数据的环境。
-- 2. 本脚本不会由应用自动执行；必须经过 DBA 审核后手工执行或纳入受控迁移工具。
-- 3. “只保留报表表”指财务业务数据只保留 fa_report。IAM、法人/账套、会话、
--    Agent 运行和审计表属于安全基础设施，不属于财务业务表，因此仍然保留。
-- 4. fin_ext_vendor_raw_bill 也会被删除。迁移后报表查询必须读取 fa_report.payload，
--    不得继续访问原始供应商账单表。
-- ============================================================================

CREATE DATABASE IF NOT EXISTS finance_agent
    DEFAULT CHARACTER SET utf8mb4
    COLLATE utf8mb4_unicode_ci;

USE finance_agent;

-- ----------------------------------------------------------------------------
-- 第一部分：删除旧模型
-- 删除顺序严格按“子表 -> 父表”，避免外键依赖错误。
-- ----------------------------------------------------------------------------

DROP TABLE IF EXISTS fa_voucher_entry;
DROP TABLE IF EXISTS fa_voucher;
DROP TABLE IF EXISTS fa_account_balance;
DROP TABLE IF EXISTS fa_account;
DROP TABLE IF EXISTS fin_ext_vendor_raw_bill;

-- 会话旧表不具备租户和对象授权字段，重建而不是在不确定归属的情况下自动回填。
-- 如需保留历史对话，必须先导出并由业务确认 tenant/member/ledger 归属。
DROP TABLE IF EXISTS fa_conversation_message;
DROP TABLE IF EXISTS fa_conversation_acl;
DROP TABLE IF EXISTS fa_agent_run;
DROP TABLE IF EXISTS fa_conversation;

DROP TABLE IF EXISTS fa_authorization_audit;
DROP TABLE IF EXISTS iam_member_ledger_scope;
DROP TABLE IF EXISTS iam_member_role;
DROP TABLE IF EXISTS iam_role_permission;
DROP TABLE IF EXISTS iam_role;
DROP TABLE IF EXISTS iam_permission;
DROP TABLE IF EXISTS fa_report;
DROP TABLE IF EXISTS fa_ledger;
DROP TABLE IF EXISTS fa_legal_entity;
DROP TABLE IF EXISTS iam_tenant_member;
DROP TABLE IF EXISTS iam_principal;
DROP TABLE IF EXISTS iam_tenant;

-- ----------------------------------------------------------------------------
-- 第二部分：身份与租户
-- ----------------------------------------------------------------------------

CREATE TABLE iam_tenant (
    id BIGINT NOT NULL AUTO_INCREMENT COMMENT '租户内部主键，不暴露给模型生成',
    tenant_code VARCHAR(64) NOT NULL COMMENT '租户稳定编码，用于管理和审计',
    tenant_name VARCHAR(200) NOT NULL COMMENT '租户显示名称',
    status VARCHAR(20) NOT NULL DEFAULT 'ACTIVE' COMMENT '状态：ACTIVE/SUSPENDED/CLOSED',
    isolation_mode VARCHAR(20) NOT NULL DEFAULT 'SHARED_SCHEMA'
        COMMENT '隔离模式：SHARED_SCHEMA/DEDICATED_SCHEMA/DEDICATED_DATABASE',
    authorization_version BIGINT NOT NULL DEFAULT 1
        COMMENT '租户授权版本；角色或范围变化时递增，用于缓存失效',
    created_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间',
    updated_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3)
        ON UPDATE CURRENT_TIMESTAMP(3) COMMENT '更新时间',
    PRIMARY KEY (id),
    UNIQUE KEY uk_tenant_code (tenant_code),
    KEY idx_tenant_status (status)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='租户主表';

CREATE TABLE iam_principal (
    id BIGINT NOT NULL AUTO_INCREMENT COMMENT '平台身份内部主键',
    issuer VARCHAR(191) NOT NULL COMMENT 'OIDC/JWT 签发者 iss',
    subject VARCHAR(191) NOT NULL COMMENT 'OIDC/JWT 用户唯一标识 sub',
    username VARCHAR(100) DEFAULT NULL COMMENT '登录名，仅用于展示，不参与授权',
    display_name VARCHAR(200) DEFAULT NULL COMMENT '用户显示名称',
    email VARCHAR(255) DEFAULT NULL COMMENT '邮箱，仅用于展示或通知策略',
    status VARCHAR(20) NOT NULL DEFAULT 'ACTIVE' COMMENT '状态：ACTIVE/LOCKED/DISABLED',
    created_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间',
    updated_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3)
        ON UPDATE CURRENT_TIMESTAMP(3) COMMENT '更新时间',
    PRIMARY KEY (id),
    UNIQUE KEY uk_principal_issuer_subject (issuer, subject),
    KEY idx_principal_status (status)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='外部身份在本系统中的映射';

CREATE TABLE iam_tenant_member (
    id BIGINT NOT NULL AUTO_INCREMENT COMMENT '租户成员内部主键',
    tenant_id BIGINT NOT NULL COMMENT '成员所属租户',
    principal_id BIGINT NOT NULL COMMENT '关联平台身份',
    member_status VARCHAR(20) NOT NULL DEFAULT 'ACTIVE'
        COMMENT '成员状态：INVITED/ACTIVE/SUSPENDED/REMOVED',
    data_scope_mode VARCHAR(20) NOT NULL DEFAULT 'SELECTED'
        COMMENT '数据范围模式：ALL/SELECTED/NONE',
    authorization_version BIGINT NOT NULL DEFAULT 1
        COMMENT '成员授权版本；权限或账套范围变化时递增',
    joined_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '加入租户时间',
    updated_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3)
        ON UPDATE CURRENT_TIMESTAMP(3) COMMENT '更新时间',
    PRIMARY KEY (id),
    UNIQUE KEY uk_member_tenant_principal (tenant_id, principal_id),
    UNIQUE KEY uk_member_tenant_id (tenant_id, id),
    KEY idx_member_principal_status (principal_id, member_status),
    CONSTRAINT fk_member_tenant FOREIGN KEY (tenant_id) REFERENCES iam_tenant(id),
    CONSTRAINT fk_member_principal FOREIGN KEY (principal_id) REFERENCES iam_principal(id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='用户在租户中的成员关系';

-- ----------------------------------------------------------------------------
-- 第三部分：RBAC 动作权限
-- ----------------------------------------------------------------------------

CREATE TABLE iam_permission (
    id BIGINT NOT NULL AUTO_INCREMENT COMMENT '权限内部主键',
    permission_code VARCHAR(100) NOT NULL COMMENT '权限编码，例如 report:read',
    permission_name VARCHAR(200) NOT NULL COMMENT '权限名称',
    risk_level VARCHAR(20) NOT NULL DEFAULT 'READ_ONLY'
        COMMENT '风险等级：READ_ONLY/EXPORT/EXTERNAL_SEND/WRITE/DELETE',
    PRIMARY KEY (id),
    UNIQUE KEY uk_permission_code (permission_code)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='全局动作权限字典，不包含租户数据';

CREATE TABLE iam_role (
    id BIGINT NOT NULL AUTO_INCREMENT COMMENT '角色内部主键',
    tenant_id BIGINT NOT NULL COMMENT '角色所属租户',
    role_code VARCHAR(64) NOT NULL COMMENT '租户内角色编码',
    role_name VARCHAR(100) NOT NULL COMMENT '角色名称',
    status VARCHAR(20) NOT NULL DEFAULT 'ACTIVE' COMMENT '状态：ACTIVE/DISABLED',
    created_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间',
    PRIMARY KEY (id),
    UNIQUE KEY uk_role_tenant_code (tenant_id, role_code),
    UNIQUE KEY uk_role_tenant_id (tenant_id, id),
    CONSTRAINT fk_role_tenant FOREIGN KEY (tenant_id) REFERENCES iam_tenant(id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='租户自定义角色';

CREATE TABLE iam_role_permission (
    tenant_id BIGINT NOT NULL COMMENT '租户ID，冗余用于阻止跨租户角色关联',
    role_id BIGINT NOT NULL COMMENT '角色ID',
    permission_id BIGINT NOT NULL COMMENT '权限ID',
    PRIMARY KEY (tenant_id, role_id, permission_id),
    CONSTRAINT fk_role_permission_role
        FOREIGN KEY (tenant_id, role_id) REFERENCES iam_role(tenant_id, id),
    CONSTRAINT fk_role_permission_permission
        FOREIGN KEY (permission_id) REFERENCES iam_permission(id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='角色动作权限';

CREATE TABLE iam_member_role (
    tenant_id BIGINT NOT NULL COMMENT '租户ID，阻止跨租户成员角色关联',
    member_id BIGINT NOT NULL COMMENT '租户成员ID',
    role_id BIGINT NOT NULL COMMENT '租户角色ID',
    PRIMARY KEY (tenant_id, member_id, role_id),
    CONSTRAINT fk_member_role_member
        FOREIGN KEY (tenant_id, member_id) REFERENCES iam_tenant_member(tenant_id, id),
    CONSTRAINT fk_member_role_role
        FOREIGN KEY (tenant_id, role_id) REFERENCES iam_role(tenant_id, id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='成员角色绑定';

-- ----------------------------------------------------------------------------
-- 第四部分：法人、账套和成员数据范围
-- ----------------------------------------------------------------------------

CREATE TABLE fa_legal_entity (
    id BIGINT NOT NULL AUTO_INCREMENT COMMENT '法人内部主键',
    tenant_id BIGINT NOT NULL COMMENT '法人所属租户',
    entity_code VARCHAR(64) NOT NULL COMMENT '租户内法人编码',
    entity_name VARCHAR(200) NOT NULL COMMENT '法人名称',
    status VARCHAR(20) NOT NULL DEFAULT 'ACTIVE' COMMENT '状态：ACTIVE/DISABLED',
    created_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间',
    updated_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3)
        ON UPDATE CURRENT_TIMESTAMP(3) COMMENT '更新时间',
    PRIMARY KEY (id),
    UNIQUE KEY uk_entity_tenant_code (tenant_id, entity_code),
    UNIQUE KEY uk_entity_tenant_id (tenant_id, id),
    CONSTRAINT fk_entity_tenant FOREIGN KEY (tenant_id) REFERENCES iam_tenant(id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='租户法人';

CREATE TABLE fa_ledger (
    id BIGINT NOT NULL AUTO_INCREMENT COMMENT '账套内部主键',
    tenant_id BIGINT NOT NULL COMMENT '账套所属租户',
    legal_entity_id BIGINT NOT NULL COMMENT '账套所属法人',
    ledger_code VARCHAR(64) NOT NULL COMMENT '租户内账套编码',
    ledger_name VARCHAR(200) NOT NULL COMMENT '账套名称',
    base_currency CHAR(3) NOT NULL DEFAULT 'CNY' COMMENT '本位币 ISO 4217 代码',
    status VARCHAR(20) NOT NULL DEFAULT 'ACTIVE' COMMENT '状态：ACTIVE/DISABLED',
    created_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间',
    updated_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3)
        ON UPDATE CURRENT_TIMESTAMP(3) COMMENT '更新时间',
    PRIMARY KEY (id),
    UNIQUE KEY uk_ledger_tenant_code (tenant_id, ledger_code),
    UNIQUE KEY uk_ledger_tenant_id (tenant_id, id),
    UNIQUE KEY uk_ledger_tenant_entity_id (tenant_id, legal_entity_id, id),
    KEY idx_ledger_entity_status (tenant_id, legal_entity_id, status),
    CONSTRAINT fk_ledger_entity
        FOREIGN KEY (tenant_id, legal_entity_id) REFERENCES fa_legal_entity(tenant_id, id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='租户财务账套';

CREATE TABLE iam_member_ledger_scope (
    tenant_id BIGINT NOT NULL COMMENT '租户ID',
    member_id BIGINT NOT NULL COMMENT '租户成员ID',
    ledger_id BIGINT NOT NULL COMMENT '成员允许访问的账套ID',
    access_level VARCHAR(20) NOT NULL DEFAULT 'READ'
        COMMENT '账套数据级别：READ/WRITE/APPROVE/ADMIN',
    created_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '授权时间',
    PRIMARY KEY (tenant_id, member_id, ledger_id),
    KEY idx_scope_ledger (tenant_id, ledger_id, member_id),
    CONSTRAINT fk_scope_member
        FOREIGN KEY (tenant_id, member_id) REFERENCES iam_tenant_member(tenant_id, id),
    CONSTRAINT fk_scope_ledger
        FOREIGN KEY (tenant_id, ledger_id) REFERENCES fa_ledger(tenant_id, id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='成员账套数据范围';

-- ----------------------------------------------------------------------------
-- 第五部分：唯一保留的财务业务表——报表
-- 每一行表示一个不可变报表版本；新版本新增行，禁止覆盖已发布版本。
-- payload 保存已经计算完成的结构化报表，不承担原始交易明细查询职责。
-- ----------------------------------------------------------------------------

CREATE TABLE fa_report (
    id BIGINT NOT NULL AUTO_INCREMENT COMMENT '报表版本内部主键',
    tenant_id BIGINT NOT NULL COMMENT '报表所属租户，所有查询必须作为首个过滤条件',
    legal_entity_id BIGINT NOT NULL COMMENT '报表所属法人',
    ledger_id BIGINT NOT NULL COMMENT '报表所属账套',
    report_id CHAR(36) CHARACTER SET ascii COLLATE ascii_bin NOT NULL
        COMMENT '逻辑报表公开ID，由服务端生成 UUID',
    report_type VARCHAR(50) NOT NULL
        COMMENT '报表类型，例如 BALANCE_SHEET/INCOME_STATEMENT/VENDOR_ANALYSIS',
    period_key VARCHAR(32) NOT NULL COMMENT '业务期间，例如 2026-09 或 2026-Q3',
    period_start DATE NOT NULL COMMENT '报表统计开始日期',
    period_end DATE NOT NULL COMMENT '报表统计结束日期',
    version_no INT NOT NULL DEFAULT 1 COMMENT '同一逻辑报表的版本号，从1递增',
    status VARCHAR(20) NOT NULL DEFAULT 'DRAFT'
        COMMENT '状态：DRAFT/PUBLISHED/ARCHIVED',
    schema_version VARCHAR(32) NOT NULL DEFAULT '1.0'
        COMMENT 'payload JSON 结构版本，供向后兼容和迁移使用',
    payload JSON NOT NULL COMMENT '结构化报表数据；禁止存储身份令牌或数据库凭据',
    source_summary JSON DEFAULT NULL COMMENT '数据来源、过滤条件、口径和证据摘要',
    content_hash CHAR(64) NOT NULL COMMENT 'payload 规范化后的 SHA-256，用于防篡改校验',
    row_count INT NOT NULL DEFAULT 0 COMMENT '生成该报表时纳入计算的来源行数',
    created_by_member_id BIGINT NOT NULL COMMENT '创建报表的租户成员',
    published_by_member_id BIGINT DEFAULT NULL COMMENT '发布报表的租户成员',
    created_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间',
    published_at DATETIME(3) DEFAULT NULL COMMENT '发布时间',
    PRIMARY KEY (id),
    UNIQUE KEY uk_report_version (tenant_id, report_id, version_no),
    UNIQUE KEY uk_report_business_version
        (tenant_id, ledger_id, report_type, period_key, version_no),
    UNIQUE KEY uk_report_tenant_id (tenant_id, id),
    KEY idx_report_query
        (tenant_id, ledger_id, report_type, period_key, status),
    KEY idx_report_created
        (tenant_id, created_at),
    CONSTRAINT fk_report_ledger
        FOREIGN KEY (tenant_id, legal_entity_id, ledger_id)
        REFERENCES fa_ledger(tenant_id, legal_entity_id, id),
    CONSTRAINT fk_report_creator
        FOREIGN KEY (tenant_id, created_by_member_id)
        REFERENCES iam_tenant_member(tenant_id, id),
    CONSTRAINT fk_report_publisher
        FOREIGN KEY (tenant_id, published_by_member_id)
        REFERENCES iam_tenant_member(tenant_id, id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='租户化财务报表版本';

-- ----------------------------------------------------------------------------
-- 第六部分：对话、对象授权和 Agent 运行
-- ----------------------------------------------------------------------------

CREATE TABLE fa_conversation (
    id BIGINT NOT NULL AUTO_INCREMENT COMMENT '会话内部主键',
    tenant_id BIGINT NOT NULL COMMENT '会话所属租户',
    conversation_id CHAR(36) CHARACTER SET ascii COLLATE ascii_bin NOT NULL
        COMMENT '会话公开ID，由服务端生成 UUID',
    owner_member_id BIGINT NOT NULL COMMENT '会话所有者成员ID',
    legal_entity_id BIGINT NOT NULL COMMENT '会话绑定法人，创建后不可由模型修改',
    ledger_id BIGINT NOT NULL COMMENT '会话绑定账套，创建后不可由模型修改',
    title VARCHAR(200) DEFAULT NULL COMMENT '会话标题',
    visibility VARCHAR(20) NOT NULL DEFAULT 'PRIVATE'
        COMMENT '可见性：PRIVATE/SHARED；共享必须通过 ACL 表',
    status VARCHAR(20) NOT NULL DEFAULT 'ACTIVE' COMMENT '状态：ACTIVE/ARCHIVED/DELETED',
    message_count INT NOT NULL DEFAULT 0 COMMENT '消息数量快照',
    last_message VARCHAR(500) DEFAULT NULL COMMENT '最后一条消息摘要，不保存完整敏感内容',
    version BIGINT NOT NULL DEFAULT 0 COMMENT '乐观锁版本',
    created_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间',
    updated_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3)
        ON UPDATE CURRENT_TIMESTAMP(3) COMMENT '更新时间',
    PRIMARY KEY (id),
    UNIQUE KEY uk_conversation_public_id (tenant_id, conversation_id),
    UNIQUE KEY uk_conversation_tenant_id (tenant_id, id),
    KEY idx_conversation_owner (tenant_id, owner_member_id, updated_at),
    KEY idx_conversation_ledger (tenant_id, ledger_id, updated_at),
    CONSTRAINT fk_conversation_owner
        FOREIGN KEY (tenant_id, owner_member_id) REFERENCES iam_tenant_member(tenant_id, id),
    CONSTRAINT fk_conversation_ledger
        FOREIGN KEY (tenant_id, legal_entity_id, ledger_id)
        REFERENCES fa_ledger(tenant_id, legal_entity_id, id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='租户化 Agent 对话';

CREATE TABLE fa_conversation_acl (
    tenant_id BIGINT NOT NULL COMMENT '租户ID，防止跨租户授权',
    conversation_pk BIGINT NOT NULL COMMENT '会话内部主键',
    grantee_member_id BIGINT NOT NULL COMMENT '被授权成员ID',
    access_level VARCHAR(20) NOT NULL DEFAULT 'READ'
        COMMENT '会话权限：READ/CONTINUE/CANCEL/MANAGE',
    granted_by_member_id BIGINT NOT NULL COMMENT '授权人成员ID',
    expires_at DATETIME(3) DEFAULT NULL COMMENT '授权到期时间，NULL 表示不自动到期',
    created_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '授权时间',
    PRIMARY KEY (tenant_id, conversation_pk, grantee_member_id),
    KEY idx_acl_grantee (tenant_id, grantee_member_id, expires_at),
    CONSTRAINT fk_acl_conversation
        FOREIGN KEY (tenant_id, conversation_pk) REFERENCES fa_conversation(tenant_id, id),
    CONSTRAINT fk_acl_grantee
        FOREIGN KEY (tenant_id, grantee_member_id) REFERENCES iam_tenant_member(tenant_id, id),
    CONSTRAINT fk_acl_grantor
        FOREIGN KEY (tenant_id, granted_by_member_id) REFERENCES iam_tenant_member(tenant_id, id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='会话对象级共享权限';

CREATE TABLE fa_agent_run (
    id BIGINT NOT NULL AUTO_INCREMENT COMMENT '运行内部主键',
    tenant_id BIGINT NOT NULL COMMENT '运行所属租户',
    run_id CHAR(36) CHARACTER SET ascii COLLATE ascii_bin NOT NULL
        COMMENT '运行公开ID，由服务端生成 UUID',
    conversation_pk BIGINT NOT NULL COMMENT '所属会话内部主键',
    requested_by_member_id BIGINT NOT NULL COMMENT '发起运行的成员',
    legal_entity_id BIGINT NOT NULL COMMENT '运行锁定法人',
    ledger_id BIGINT NOT NULL COMMENT '运行锁定账套',
    status VARCHAR(20) NOT NULL DEFAULT 'QUEUED'
        COMMENT '状态：QUEUED/RUNNING/SUCCEEDED/FAILED/CANCELLED',
    cancel_requested TINYINT(1) NOT NULL DEFAULT 0 COMMENT '是否已请求取消',
    authorization_version BIGINT NOT NULL COMMENT '创建运行时的授权版本快照',
    request_hash CHAR(64) DEFAULT NULL COMMENT '请求参数摘要，用于幂等和审计',
    error_code VARCHAR(64) DEFAULT NULL COMMENT '失败错误码，不记录敏感堆栈',
    queued_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '入队时间',
    started_at DATETIME(3) DEFAULT NULL COMMENT '开始执行时间',
    completed_at DATETIME(3) DEFAULT NULL COMMENT '终止时间',
    updated_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3)
        ON UPDATE CURRENT_TIMESTAMP(3) COMMENT '更新时间',
    PRIMARY KEY (id),
    UNIQUE KEY uk_run_public_id (tenant_id, run_id),
    UNIQUE KEY uk_run_tenant_id (tenant_id, id),
    KEY idx_run_conversation (tenant_id, conversation_pk, queued_at),
    KEY idx_run_schedule (tenant_id, status, queued_at),
    CONSTRAINT fk_run_conversation
        FOREIGN KEY (tenant_id, conversation_pk) REFERENCES fa_conversation(tenant_id, id),
    CONSTRAINT fk_run_requester
        FOREIGN KEY (tenant_id, requested_by_member_id) REFERENCES iam_tenant_member(tenant_id, id),
    CONSTRAINT fk_run_ledger
        FOREIGN KEY (tenant_id, legal_entity_id, ledger_id)
        REFERENCES fa_ledger(tenant_id, legal_entity_id, id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='一次 Agent 执行及取消状态';

CREATE TABLE fa_conversation_message (
    id BIGINT NOT NULL AUTO_INCREMENT COMMENT '消息内部主键',
    tenant_id BIGINT NOT NULL COMMENT '消息所属租户，冗余用于强制隔离',
    conversation_pk BIGINT NOT NULL COMMENT '会话内部主键',
    conversation_id CHAR(36) CHARACTER SET ascii COLLATE ascii_bin NOT NULL
        COMMENT '会话公开ID冗余，用于兼容 Spring AI conversationId',
    sequence_no BIGINT NOT NULL COMMENT '会话内单调递增序号',
    run_id CHAR(36) CHARACTER SET ascii COLLATE ascii_bin DEFAULT NULL COMMENT '产生消息的运行ID',
    role VARCHAR(20) NOT NULL COMMENT '消息角色：user/assistant/system/tool',
    content MEDIUMTEXT NOT NULL COMMENT '消息正文',
    intent_type VARCHAR(50) DEFAULT NULL COMMENT '识别出的意图类型',
    tool_name VARCHAR(100) DEFAULT NULL COMMENT '工具名称',
    tool_args JSON DEFAULT NULL COMMENT '脱敏后的工具参数',
    tool_result JSON DEFAULT NULL COMMENT '脱敏后的工具结果',
    created_by_member_id BIGINT DEFAULT NULL COMMENT '用户消息创建人；系统消息可为空',
    created_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间',
    PRIMARY KEY (id),
    UNIQUE KEY uk_message_sequence (tenant_id, conversation_pk, sequence_no),
    KEY idx_message_public_conversation (tenant_id, conversation_id, sequence_no),
    KEY idx_message_run (tenant_id, run_id),
    CONSTRAINT fk_message_conversation
        FOREIGN KEY (tenant_id, conversation_pk) REFERENCES fa_conversation(tenant_id, id),
    CONSTRAINT fk_message_creator
        FOREIGN KEY (tenant_id, created_by_member_id) REFERENCES iam_tenant_member(tenant_id, id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='租户化会话消息';

-- ----------------------------------------------------------------------------
-- 第七部分：追加写授权审计
-- 生产环境应给应用账号 INSERT/SELECT 权限，但不给 UPDATE/DELETE 权限。
-- ----------------------------------------------------------------------------

CREATE TABLE fa_authorization_audit (
    id BIGINT NOT NULL AUTO_INCREMENT COMMENT '审计流水主键',
    tenant_id BIGINT DEFAULT NULL COMMENT '租户ID；认证失败时可能为空',
    principal_id BIGINT DEFAULT NULL COMMENT '平台身份ID',
    member_id BIGINT DEFAULT NULL COMMENT '租户成员ID',
    request_id VARCHAR(64) NOT NULL COMMENT '请求追踪ID',
    conversation_id CHAR(36) DEFAULT NULL COMMENT '关联会话公开ID',
    run_id CHAR(36) DEFAULT NULL COMMENT '关联运行公开ID',
    action_code VARCHAR(100) NOT NULL COMMENT '被授权动作，例如 report:read',
    resource_type VARCHAR(50) NOT NULL COMMENT '资源类型，例如 REPORT/CONVERSATION/RUN',
    resource_id VARCHAR(100) DEFAULT NULL COMMENT '资源公开ID',
    decision VARCHAR(10) NOT NULL COMMENT '授权结果：ALLOW/DENY',
    reason_code VARCHAR(64) NOT NULL COMMENT '机器可读决策原因',
    authorization_version BIGINT DEFAULT NULL COMMENT '授权版本快照',
    client_ip VARCHAR(64) DEFAULT NULL COMMENT '客户端IP',
    parameter_hash CHAR(64) DEFAULT NULL COMMENT '敏感参数规范化哈希，不记录原值',
    created_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '审计时间',
    PRIMARY KEY (id),
    KEY idx_audit_tenant_time (tenant_id, created_at),
    KEY idx_audit_request (request_id),
    KEY idx_audit_run (tenant_id, run_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='不可变授权决策审计';

-- ----------------------------------------------------------------------------
-- 第八部分：权限字典基础数据
-- 使用 INSERT IGNORE 保证脚本重放时不会产生重复权限。
-- ----------------------------------------------------------------------------

INSERT IGNORE INTO iam_permission (permission_code, permission_name, risk_level) VALUES
('conversation:create', '创建会话', 'WRITE'),
('conversation:read',   '读取会话', 'READ_ONLY'),
('conversation:share',  '共享会话', 'WRITE'),
('conversation:cancel', '取消本人运行', 'WRITE'),
('conversation:cancel:any', '取消任意成员运行', 'WRITE'),
('report:read',         '读取报表', 'READ_ONLY'),
('report:create',       '创建报表草稿', 'WRITE'),
('report:publish',      '发布报表', 'WRITE'),
('report:export',       '导出报表', 'EXPORT'),
('external:send',       '向外部收件人发送报表', 'EXTERNAL_SEND'),
('tenant:member:manage','管理租户成员与权限', 'WRITE');

-- 脚本结束。执行后必须先创建租户、身份、成员、法人、账套及角色绑定，
-- 应用请求才会通过安全边界；禁止创建无租户的“超级系统上下文”。
