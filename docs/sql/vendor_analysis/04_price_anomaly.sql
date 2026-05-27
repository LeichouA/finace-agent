-- ========================================
-- 价格异常检测报表
-- 文件: 04_price_anomaly.sql
-- 用途: 发现价格波动异常
-- ========================================

SELECT 
    supplier_id AS '供应商ID',
    supplier_name AS '供应商名称',
    t AS '药材名称',
    u AS '单位',
    
    -- 价格统计
    COUNT(DISTINCT price_supply) AS '供货价种类数',
    ROUND(MIN(price_supply), 4) AS '最低供货价',
    ROUND(MAX(price_supply), 4) AS '最高供货价',
    ROUND(AVG(price_supply), 4) AS '平均供货价',
    ROUND(STDDEV(price_supply), 4) AS '供货价标准差',
    
    -- 价差分析
    ROUND(MAX(price_supply) - MIN(price_supply), 4) AS '绝对价差',
    CONCAT(ROUND((MAX(price_supply) - MIN(price_supply)) / NULLIF(MIN(price_supply), 0) * 100, 2), '%') AS '波动幅度',
    
    -- 销售价分析
    ROUND(MIN(op), 4) AS '最低销售价',
    ROUND(MAX(op), 4) AS '最高销售价',
    
    -- 业务量
    ROUND(SUM(q), 4) AS '总数量',
    ROUND(SUM(total_sale_money), 2) AS '总销售金额',
    
    -- 异常标记
    CASE 
        WHEN (MAX(price_supply) - MIN(price_supply)) / NULLIF(MIN(price_supply), 0) > 0.3 THEN '⚠️ 高波动'
        WHEN (MAX(price_supply) - MIN(price_supply)) / NULLIF(MIN(price_supply), 0) > 0.1 THEN '⚡ 中等波动'
        ELSE '✅ 正常'
    END AS '波动预警'

FROM fin_ext_vendor_raw_bill
WHERE 
    cost_period = :cost_period
    AND supplier_id = :supplier_id
    AND verify_status IN (0, 1)
    AND price_supply > 0
GROUP BY 
    supplier_id, supplier_name, t, u
HAVING COUNT(DISTINCT price_supply) > 1
ORDER BY 
    (MAX(price_supply) - MIN(price_supply)) / NULLIF(MIN(price_supply), 0) DESC;
