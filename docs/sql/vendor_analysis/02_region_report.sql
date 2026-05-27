-- ========================================
-- 供应商药材地区分布报表
-- 文件: 02_region_report.sql
-- 用途: 分析销售区域分布
-- ========================================

SELECT 
    r.supplier_id AS '供应商ID',
    r.supplier_name AS '供应商名称',
    r.t AS '药材名称',
    r.receiver_province_name AS '省份',
    r.receiver_city_name AS '城市',
    
    ROUND(SUM(r.total_sale_money), 2) AS '销售金额',
    ROUND(SUM(r.q * r.price_supply), 2) AS '供货成本',
    ROUND(SUM(r.total_sale_money - r.q * r.price_supply), 2) AS '毛利额',
    CONCAT(ROUND(SUM(r.total_sale_money - r.q * r.price_supply) / NULLIF(SUM(r.total_sale_money), 0) * 100, 2), '%') AS '毛利率',
    ROUND(SUM(r.q), 4) AS '总数量',
    COUNT(DISTINCT r.orderid) AS '订单数',
    SUM(r.amount) AS '总帖数',
    
    -- 占比计算
    ROUND(SUM(r.total_sale_money) / NULLIF(SUM(SUM(r.total_sale_money)) OVER(
        PARTITION BY r.supplier_id, r.t
    ), 0) * 100, 2) AS '金额占比(%)'

FROM fin_ext_vendor_raw_bill r
WHERE 
    r.cost_period = :cost_period
    AND r.supplier_id = :supplier_id
    AND r.verify_status IN (0, 1)
GROUP BY 
    r.supplier_id, r.supplier_name, r.t, 
    r.receiver_province_name, r.receiver_city_name
ORDER BY 
    r.supplier_id, r.t, SUM(r.total_sale_money) DESC;
