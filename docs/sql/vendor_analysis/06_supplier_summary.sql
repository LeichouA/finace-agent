-- ========================================
-- 供应商月度汇总报表
-- 文件: 06_supplier_summary.sql
-- 用途: 供应商整体经营概况（不含药材维度）
-- ========================================

SELECT 
    supplier_id AS '供应商ID',
    supplier_name AS '供应商名称',
    MAX(supplier_gid) AS '供应商类型',
    MAX(self_type) AS '自备厂商类型',
    cost_period AS '账期',
    
    -- 核心指标
    ROUND(SUM(total_sale_money), 2) AS '总销售金额',
    ROUND(SUM(medicine_amount), 2) AS '药材金额',
    ROUND(SUM(q * price_supply), 2) AS '总供货成本',
    ROUND(SUM(total_sale_money - q * price_supply), 2) AS '总毛利额',
    CONCAT(ROUND(SUM(total_sale_money - q * price_supply) / NULLIF(SUM(total_sale_money), 0) * 100, 2), '%') AS '综合毛利率',
    
    -- 业务量
    ROUND(SUM(q), 4) AS '总数量',
    SUM(amount) AS '总帖数',
    COUNT(DISTINCT orderid) AS '订单数',
    COUNT(DISTINCT medicine_id) AS '药材种类数',
    COUNT(DISTINCT patient_name) AS '患者数',
    
    -- 地区覆盖
    COUNT(DISTINCT receiver_province_name) AS '覆盖省份数',
    COUNT(DISTINCT receiver_city_name) AS '覆盖城市数',
    
    -- 运营质量
    SUM(CASE WHEN is_ship = 99 THEN 1 ELSE 0 END) AS '退款订单数',
    CONCAT(ROUND(SUM(CASE WHEN is_ship = 99 THEN 1 ELSE 0 END) / NULLIF(COUNT(DISTINCT orderid), 0) * 100, 2), '%') AS '退款率',
    SUM(CASE WHEN redo_flag = 1 THEN 1 ELSE 0 END) AS '转单重做数',
    SUM(CASE WHEN verify_status = 2 THEN 1 ELSE 0 END) AS '校验失败数'

FROM fin_ext_vendor_raw_bill
WHERE 
    cost_period = :cost_period
    AND verify_status IN (0, 1)
GROUP BY 
    supplier_id, supplier_name, cost_period
ORDER BY 
    SUM(total_sale_money) DESC;
