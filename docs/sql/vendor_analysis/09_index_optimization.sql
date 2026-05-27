-- ========================================
-- fin_ext_vendor_raw_bill 表索引优化
-- 解决查询超时问题
-- ========================================

USE finance_agent;

-- 1. 核心复合索引：覆盖最常用的查询模式 (verify_status + cost_period)
-- 几乎所有查询都有这两个条件，这是最重要的索引
CREATE INDEX idx_verify_cost_period ON fin_ext_vendor_raw_bill(verify_status, cost_period);

-- 2. 供应商维度复合索引：覆盖按供应商+账期查询的场景
-- 用于 supplierTrend, supplierProfile 等查询
CREATE INDEX idx_verify_cost_supplier ON fin_ext_vendor_raw_bill(verify_status, cost_period, supplier_id);

-- 3. 供应商药材复合索引：覆盖供应商+药材的精确查询
-- 用于 01_main_report.sql 等核心报表
CREATE INDEX idx_verify_cost_supplier_medicine ON fin_ext_vendor_raw_bill(verify_status, cost_period, supplier_id, medicine_id);

-- 4. 订单号索引：用于 COUNT(DISTINCT orderid) 和订单关联
CREATE INDEX idx_orderid ON fin_ext_vendor_raw_bill(orderid);

-- 5. 药材名称索引：用于 GROUP BY t, code
CREATE INDEX idx_medicine_t_code ON fin_ext_vendor_raw_bill(t(50), code(20));

-- 6. 贵细药材索引：用于 valuableMedicineAnalysis
CREATE INDEX idx_verify_valuable ON fin_ext_vendor_raw_bill(verify_status, is_valuable, cost_period);

-- 7. 剂型索引：用于 formDistribution
CREATE INDEX idx_verify_form ON fin_ext_vendor_raw_bill(verify_status, cost_period, recipel_form_id);

-- ========================================
-- 验证索引创建结果
-- ========================================
-- SHOW INDEX FROM fin_ext_vendor_raw_bill;

-- ========================================
-- 分析表统计信息（可选，帮助优化器选择索引）
-- ========================================
-- ANALYZE TABLE fin_ext_vendor_raw_bill;
