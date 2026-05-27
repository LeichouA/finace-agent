-- ========================================
-- 供应商月度环比分析
-- 文件: 08_month_comparison.sql
-- 用途: 对比本月与上月数据
-- ========================================

WITH current_month AS (
    SELECT 
        supplier_id,
        supplier_name,
        t AS medicine_name,
        SUM(total_sale_money) AS sales_amount,
        SUM(q) AS total_qty,
        COUNT(DISTINCT orderid) AS order_count,
        SUM(total_sale_money - q * price_supply) AS profit
    FROM fin_ext_vendor_raw_bill
    WHERE cost_period = :cost_period
      AND supplier_id = :supplier_id
      AND verify_status IN (0, 1)
    GROUP BY supplier_id, supplier_name, t
),
previous_month AS (
    SELECT 
        supplier_id,
        supplier_name,
        t AS medicine_name,
        SUM(total_sale_money) AS sales_amount,
        SUM(q) AS total_qty,
        COUNT(DISTINCT orderid) AS order_count,
        SUM(total_sale_money - q * price_supply) AS profit
    FROM fin_ext_vendor_raw_bill
    WHERE cost_period = :previous_period
      AND supplier_id = :supplier_id
      AND verify_status IN (0, 1)
    GROUP BY supplier_id, supplier_name, t
)

SELECT 
    COALESCE(c.supplier_id, p.supplier_id) AS '供应商ID',
    COALESCE(c.supplier_name, p.supplier_name) AS '供应商名称',
    COALESCE(c.medicine_name, p.medicine_name) AS '药材名称',
    
    -- 本月数据
    ROUND(COALESCE(c.sales_amount, 0), 2) AS '本月销售金额',
    ROUND(COALESCE(c.total_qty, 0), 4) AS '本月数量',
    COALESCE(c.order_count, 0) AS '本月订单数',
    ROUND(COALESCE(c.profit, 0), 2) AS '本月毛利',
    
    -- 上月数据
    ROUND(COALESCE(p.sales_amount, 0), 2) AS '上月销售金额',
    ROUND(COALESCE(p.total_qty, 0), 4) AS '上月数量',
    COALESCE(p.order_count, 0) AS '上月订单数',
    ROUND(COALESCE(p.profit, 0), 2) AS '上月毛利',
    
    -- 环比变化
    ROUND(COALESCE(c.sales_amount, 0) - COALESCE(p.sales_amount, 0), 2) AS '销售金额变化',
    CONCAT(ROUND((COALESCE(c.sales_amount, 0) - COALESCE(p.sales_amount, 0)) / NULLIF(p.sales_amount, 0) * 100, 2), '%') AS '销售环比',
    ROUND(COALESCE(c.profit, 0) - COALESCE(p.profit, 0), 2) AS '毛利变化',
    CONCAT(ROUND((COALESCE(c.profit, 0) - COALESCE(p.profit, 0)) / NULLIF(p.profit, 0) * 100, 2), '%') AS '毛利环比',
    
    -- 状态标记
    CASE 
        WHEN c.medicine_name IS NULL THEN '🔴 本月无销售'
        WHEN p.medicine_name IS NULL THEN '🟢 本月新增'
        WHEN c.sales_amount > p.sales_amount * 1.2 THEN '📈 大幅增长'
        WHEN c.sales_amount < p.sales_amount * 0.8 THEN '📉 大幅下降'
        ELSE '➡️ 基本持平'
    END AS '趋势标记'

FROM current_month c
FULL OUTER JOIN previous_month p 
    ON c.supplier_id = p.supplier_id 
    AND c.medicine_name = p.medicine_name
ORDER BY COALESCE(c.sales_amount, 0) DESC;
