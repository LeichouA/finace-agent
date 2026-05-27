-- ========================================
-- 供应商药材月度综合统计主报表
-- 文件: 01_main_report.sql
-- 用途: 全面分析某供应商某药材的核心指标
-- ========================================

SELECT 
    -- ========== 基础信息 ==========
    supplier_id AS '供应商ID',
    supplier_name AS '供应商名称',
    medicine_id AS '药材ID',
    t AS '药材名称',
    u AS '单位',
    cost_period AS '账期',
    
    -- ========== 核心金额指标 ==========
    ROUND(SUM(total_sale_money), 2) AS '总销售金额',
    ROUND(SUM(medicine_amount), 2) AS '药材金额',
    ROUND(SUM(q * op), 2) AS '实际单价销售金额',
    ROUND(SUM(q * p), 2) AS '销售单价金额',
    ROUND(SUM(q * price_supply), 2) AS '实时供货成本',
    ROUND(SUM(q * sp), 2) AS '传单供货成本',
    
    -- ========== 毛利分析 ==========
    ROUND(SUM(total_sale_money - q * price_supply), 2) AS '毛利额',
    CONCAT(ROUND(SUM(total_sale_money - q * price_supply) / NULLIF(SUM(total_sale_money), 0) * 100, 2), '%') AS '毛利率',
    
    -- ========== 价格分析 ==========
    ROUND(AVG(op), 4) AS '平均实际销售单价',
    ROUND(AVG(price_supply), 4) AS '平均实时供货价',
    ROUND(AVG(sp), 4) AS '平均传单供货价',
    ROUND(AVG(ABS(op - price_supply) / NULLIF(price_supply, 0) * 100), 2) AS '进销差价率均值(%)',
    ROUND(AVG(ABS(sp - price_supply) / NULLIF(price_supply, 0) * 100), 2) AS '供货价波动率(%)',
    
    -- ========== 贵细药材 ==========
    SUM(CASE WHEN is_valuable = 1 THEN total_sale_money ELSE 0 END) AS '贵细销售金额',
    SUM(CASE WHEN is_valuable = 1 THEN q ELSE 0 END) AS '贵细数量',
    SUM(CASE WHEN is_valuable_settle = 1 THEN total_sale_money ELSE 0 END) AS '贵细结算金额',
    
    -- ========== 数量指标 ==========
    ROUND(SUM(q), 4) AS '总数量',
    SUM(amount) AS '总帖数',
    ROUND(AVG(q), 4) AS '平均单帖用量',
    COUNT(DISTINCT orderid) AS '订单数',
    COUNT(*) AS '明细行数',
    
    -- ========== 业务来源分布 ==========
    SUM(CASE WHEN biz_source = 1 THEN total_sale_money ELSE 0 END) AS '云诊金额',
    SUM(CASE WHEN biz_source = 2 THEN total_sale_money ELSE 0 END) AS '云管金额',
    ROUND(SUM(CASE WHEN biz_source = 1 THEN total_sale_money ELSE 0 END) / NULLIF(SUM(total_sale_money), 0) * 100, 2) AS '云诊占比(%)',
    
    -- ========== 剂型分布 ==========
    ROUND(SUM(CASE WHEN recipel_form_id = 101 THEN total_sale_money ELSE 0 END), 2) AS '中药饮片金额',
    ROUND(SUM(CASE WHEN recipel_form_id = 102 THEN total_sale_money ELSE 0 END), 2) AS '浓缩丸金额',
    ROUND(SUM(CASE WHEN recipel_form_id = 103 THEN total_sale_money ELSE 0 END), 2) AS '颗粒剂金额',
    ROUND(SUM(CASE WHEN recipel_form_id = 104 THEN total_sale_money ELSE 0 END), 2) AS '粉剂金额',
    ROUND(SUM(CASE WHEN recipel_form_id = 105 THEN total_sale_money ELSE 0 END), 2) AS '大蜜丸金额',
    ROUND(SUM(CASE WHEN recipel_form_id = 130 THEN total_sale_money ELSE 0 END), 2) AS '膏方金额',
    ROUND(SUM(CASE WHEN recipel_form_id = 118 THEN total_sale_money ELSE 0 END), 2) AS '中成药金额',
    
    -- ========== 订单状态分布 ==========
    SUM(CASE WHEN is_ship = 0 THEN 1 ELSE 0 END) AS '待处理',
    SUM(CASE WHEN is_ship = 1 THEN 1 ELSE 0 END) AS '已发货',
    SUM(CASE WHEN is_ship = 2 THEN 1 ELSE 0 END) AS '已传真',
    SUM(CASE WHEN is_ship = 3 THEN 1 ELSE 0 END) AS '已签收',
    SUM(CASE WHEN is_ship = 4 THEN 1 ELSE 0 END) AS '已派单',
    SUM(CASE WHEN is_ship = 5 THEN 1 ELSE 0 END) AS '运输中',
    SUM(CASE WHEN is_ship = 10 THEN 1 ELSE 0 END) AS '接方',
    SUM(CASE WHEN is_ship = 99 THEN 1 ELSE 0 END) AS '已退款',
    
    -- ========== 转单重做 ==========
    SUM(CASE WHEN redo_flag = 1 THEN 1 ELSE 0 END) AS '转单重做数',
    ROUND(SUM(CASE WHEN redo_flag = 1 THEN total_sale_money ELSE 0 END), 2) AS '转单重做金额',
    CONCAT(ROUND(SUM(CASE WHEN redo_flag = 1 THEN 1 ELSE 0 END) / NULLIF(COUNT(*), 0) * 100, 2), '%') AS '转单重做率',
    
    -- ========== 校验状态 ==========
    SUM(CASE WHEN verify_status = 0 THEN 1 ELSE 0 END) AS '未校验',
    SUM(CASE WHEN verify_status = 1 THEN 1 ELSE 0 END) AS '校验成功',
    SUM(CASE WHEN verify_status = 2 THEN 1 ELSE 0 END) AS '校验失败',
    
    -- ========== 供应商信息 ==========
    MAX(supplier_gid) AS '供应商类型(1自备/2煎药)',
    MAX(self_type) AS '自备厂商类型(1分中心/2点中心/3支中心)'

FROM fin_ext_vendor_raw_bill
WHERE 
    cost_period = :cost_period
    AND supplier_id = :supplier_id
    AND medicine_id = :medicine_id
    AND verify_status IN (0, 1)
GROUP BY 
    supplier_id, supplier_name, medicine_id, t, u, cost_period
ORDER BY SUM(total_sale_money) DESC;
