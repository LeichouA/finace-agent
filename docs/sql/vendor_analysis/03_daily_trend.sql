-- ========================================
-- 供应商药材每日趋势报表
-- 文件: 03_daily_trend.sql
-- 用途: 监控日销售额变化
-- ========================================

SELECT 
    supplier_id AS '供应商ID',
    supplier_name AS '供应商名称',
    t AS '药材名称',
    timepay_day AS '支付日期',
    
    -- 金额
    ROUND(SUM(total_sale_money), 2) AS '销售金额',
    ROUND(SUM(q * price_supply), 2) AS '供货成本',
    ROUND(SUM(total_sale_money - q * price_supply), 2) AS '毛利额',
    
    -- 数量
    ROUND(SUM(q), 4) AS '总数量',
    SUM(amount) AS '总帖数',
    
    -- 订单
    COUNT(DISTINCT orderid) AS '订单数',
    COUNT(*) AS '明细行数',
    
    -- 环比
    LAG(SUM(total_sale_money)) OVER(
        PARTITION BY supplier_id, t ORDER BY timepay_day
    ) AS '前一日金额',
    ROUND((SUM(total_sale_money) - LAG(SUM(total_sale_money)) OVER(
        PARTITION BY supplier_id, t ORDER BY timepay_day
    )) / NULLIF(LAG(SUM(total_sale_money)) OVER(
        PARTITION BY supplier_id, t ORDER BY timepay_day
    ), 0) * 100, 2) AS '环比增长(%)'

FROM fin_ext_vendor_raw_bill
WHERE 
    cost_period = :cost_period
    AND supplier_id = :supplier_id
    AND verify_status IN (0, 1)
GROUP BY 
    supplier_id, supplier_name, t, timepay_day
ORDER BY 
    supplier_id, t, timepay_day;
