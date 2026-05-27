-- ========================================
-- 供应商药材排行榜
-- 文件: 07_medicine_ranking.sql
-- 用途: 某供应商的药材销售排行
-- ========================================

SELECT 
    supplier_id AS '供应商ID',
    supplier_name AS '供应商名称',
    t AS '药材名称',
    u AS '单位',
    
    -- 金额指标
    ROUND(SUM(total_sale_money), 2) AS '销售金额',
    ROUND(SUM(q * price_supply), 2) AS '供货成本',
    ROUND(SUM(total_sale_money - q * price_supply), 2) AS '毛利额',
    CONCAT(ROUND(SUM(total_sale_money - q * price_supply) / NULLIF(SUM(total_sale_money), 0) * 100, 2), '%') AS '毛利率',
    
    -- 数量指标
    ROUND(SUM(q), 4) AS '总数量',
    SUM(amount) AS '总帖数',
    
    -- 订单指标
    COUNT(DISTINCT orderid) AS '订单数',
    
    -- 贵细标记
    MAX(is_valuable) AS '是否贵细',
    
    -- 排名
    ROW_NUMBER() OVER(PARTITION BY supplier_id ORDER BY SUM(total_sale_money) DESC) AS '金额排名',
    ROW_NUMBER() OVER(PARTITION BY supplier_id ORDER BY SUM(q) DESC) AS '数量排名',
    ROW_NUMBER() OVER(PARTITION BY supplier_id ORDER BY SUM(total_sale_money - q * price_supply) DESC) AS '毛利排名'

FROM fin_ext_vendor_raw_bill
WHERE 
    cost_period = :cost_period
    AND supplier_id = :supplier_id
    AND verify_status IN (0, 1)
GROUP BY 
    supplier_id, supplier_name, t, u
ORDER BY 
    SUM(total_sale_money) DESC;
