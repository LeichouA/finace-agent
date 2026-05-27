-- ========================================
-- 药库分布统计报表
-- 文件: 05_storage_report.sql
-- 用途: 分析各药库贡献
-- ========================================

SELECT 
    supplier_id AS '供应商ID',
    supplier_name AS '供应商名称',
    storage_id AS '药库ID',
    
    ROUND(SUM(total_sale_money), 2) AS '销售金额',
    ROUND(SUM(q * price_supply), 2) AS '供货成本',
    ROUND(SUM(total_sale_money - q * price_supply), 2) AS '毛利额',
    CONCAT(ROUND(SUM(total_sale_money - q * price_supply) / NULLIF(SUM(total_sale_money), 0) * 100, 2), '%') AS '毛利率',
    ROUND(SUM(q), 4) AS '总数量',
    COUNT(DISTINCT orderid) AS '订单数',
    COUNT(DISTINCT medicine_id) AS '药材种类数',
    
    -- 占比
    ROUND(SUM(total_sale_money) / NULLIF(SUM(SUM(total_sale_money)) OVER(
        PARTITION BY supplier_id
    ), 0) * 100, 2) AS '金额占比(%)'

FROM fin_ext_vendor_raw_bill
WHERE 
    cost_period = :cost_period
    AND supplier_id = :supplier_id
    AND verify_status IN (0, 1)
GROUP BY 
    supplier_id, supplier_name, storage_id
ORDER BY 
    supplier_id, SUM(total_sale_money) DESC;
