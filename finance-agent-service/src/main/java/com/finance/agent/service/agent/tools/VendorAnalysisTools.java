package com.finance.agent.service.agent.tools;

import com.finance.agent.core.semantic.MetricRegistry;
import com.finance.agent.service.mapper.VendorRawBillMapper;
import org.springframework.ai.tool.annotation.Tool;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.stream.Collectors;

/**
 * 供应商数据分析工具集
 *
 * 提供给 VendorAnalysisAgent 调用的工具方法
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class VendorAnalysisTools {

    private final VendorRawBillMapper vendorRawBillMapper;
    private final MetricRegistry metricRegistry;

    // ==================== 供应商分析 ====================

    @Tool(description = "获取供应商销售汇总。返回指定账期各供应商的销售额、订单数、毛利等数据。参数：costPeriod-成本账期(格式:2026-03)，不传则使用最新账期")
    public Map<String, Object> getSupplierSummary(String costPeriod) {
        long startTime = System.currentTimeMillis();
        log.info("[VendorAnalysisTools] 获取供应商销售汇总: costPeriod={}", costPeriod);

        if (costPeriod == null || costPeriod.isEmpty()) {
            costPeriod = vendorRawBillMapper.getLatestPeriod();
        }

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("success", true);
        result.put("costPeriod", costPeriod);
        result.put("queryTime", LocalDate.now().toString());

        try {
            long queryStart = System.currentTimeMillis();
            List<Map<String, Object>> summary = vendorRawBillMapper.supplierSummary(costPeriod);
            log.info("[VendorAnalysisTools] supplierSummary SQL耗时: {}ms, 返回{}条记录", 
                     System.currentTimeMillis() - queryStart, summary.size());

            // 计算汇总统计
            BigDecimal totalSaleAmount = BigDecimal.ZERO;
            BigDecimal totalGrossProfit = BigDecimal.ZERO;
            int totalOrders = 0;

            for (Map<String, Object> row : summary) {
                BigDecimal saleAmount = toBigDecimal(row.get("totalSaleAmount"));
                BigDecimal grossProfit = toBigDecimal(row.get("totalGrossProfit"));
                totalSaleAmount = totalSaleAmount.add(saleAmount);
                totalGrossProfit = totalGrossProfit.add(grossProfit);
                totalOrders += toInt(row.get("orderCount"));
            }

            result.put("supplierCount", summary.size());
            result.put("totalOrders", totalOrders);
            result.put("totalSaleAmount", totalSaleAmount);
            result.put("totalGrossProfit", totalGrossProfit);
            result.put("avgGrossProfitRate", totalSaleAmount.compareTo(BigDecimal.ZERO) > 0
                    ? totalGrossProfit.divide(totalSaleAmount, 4, RoundingMode.HALF_UP).multiply(BigDecimal.valueOf(100))
                    : BigDecimal.ZERO);
            result.put("supplierDetails", summary);
            result.put("evidence", List.of(
                    metricRegistry.evidence("sale_amount", costPeriod, "getSupplierSummary", summary.size()),
                    metricRegistry.evidence("gross_profit", costPeriod, "getSupplierSummary", summary.size()),
                    metricRegistry.evidence("order_count", costPeriod, "getSupplierSummary", summary.size())
            ));

            result.put("message", String.format("账期 %s 共 %d 家供应商，总销售额 %s 元，总毛利 %s 元",
                    costPeriod, summary.size(), formatMoney(totalSaleAmount), formatMoney(totalGrossProfit)));

        } catch (Exception e) {
            log.error("获取供应商汇总失败", e);
            result.put("success", false);
            result.put("error", e.getMessage());
        }

        log.info("[VendorAnalysisTools] getSupplierSummary 总耗时: {}ms", 
                 System.currentTimeMillis() - startTime);
        return result;
    }

    @Tool(description = "获取供应商销售趋势。返回指定供应商在一段时间内的销售趋势数据。参数：supplierId-供应商ID或名称，startPeriod-开始账期，endPeriod-结束账期")
    public Map<String, Object> getSupplierTrend(String supplierId, String startPeriod, String endPeriod) {
        log.info("[VendorAnalysisTools] 获取供应商销售趋势: supplierId={}, startPeriod={}, endPeriod={}",
                supplierId, startPeriod, endPeriod);

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("success", true);
        result.put("supplierId", supplierId);

        try {
            // 解析供应商ID
            Integer numericId = parseSupplierId(supplierId);
            if (numericId == null) {
                result.put("success", false);
                result.put("message", "无法识别供应商ID，请提供数字ID或先搜索供应商");
                return result;
            }

            List<Map<String, Object>> trends = vendorRawBillMapper.supplierTrend(
                    numericId, startPeriod, endPeriod);

            // 计算同比环比
            if (trends.size() >= 2) {
                for (int i = 1; i < trends.size(); i++) {
                    Map<String, Object> current = trends.get(i);
                    Map<String, Object> previous = trends.get(i - 1);

                    BigDecimal currentSale = toBigDecimal(current.get("totalSaleAmount"));
                    BigDecimal previousSale = toBigDecimal(previous.get("totalSaleAmount"));

                    if (previousSale.compareTo(BigDecimal.ZERO) > 0) {
                        BigDecimal growth = currentSale.subtract(previousSale)
                                .divide(previousSale, 4, RoundingMode.HALF_UP)
                                .multiply(BigDecimal.valueOf(100));
                        current.put("momGrowth", growth); // 环比增长
                    }
                }
            }

            result.put("trends", trends);
            result.put("periodCount", trends.size());
            result.put("message", String.format("供应商 %s 在 %s 至 %s 期间共 %d 个账期数据",
                    supplierId, startPeriod, endPeriod, trends.size()));

        } catch (Exception e) {
            log.error("获取供应商趋势失败", e);
            result.put("success", false);
            result.put("error", e.getMessage());
        }

        return result;
    }

    @Tool(description = "获取供应商销售占比排名。返回各供应商销售额占总销售额的百分比排名。参数：costPeriod-成本账期")
    public Map<String, Object> getSupplierSalePercent(String costPeriod) {
        log.info("[VendorAnalysisTools] 获取供应商销售占比: costPeriod={}", costPeriod);

        if (costPeriod == null || costPeriod.isEmpty()) {
            costPeriod = vendorRawBillMapper.getLatestPeriod();
        }

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("success", true);
        result.put("costPeriod", costPeriod);

        try {
            // 优化：移除子查询，在应用层计算占比
            List<Map<String, Object>> ranking = vendorRawBillMapper.supplierSaleAmount(costPeriod);

            // 计算总销售额
            BigDecimal totalSaleAmount = ranking.stream()
                    .map(row -> toBigDecimal(row.get("totalSaleAmount")))
                    .reduce(BigDecimal.ZERO, BigDecimal::add);

            // 计算各供应商占比
            BigDecimal cumulativePercent = BigDecimal.ZERO;
            for (Map<String, Object> row : ranking) {
                BigDecimal saleAmount = toBigDecimal(row.get("totalSaleAmount"));
                BigDecimal percent = totalSaleAmount.compareTo(BigDecimal.ZERO) > 0
                        ? saleAmount.divide(totalSaleAmount, 4, RoundingMode.HALF_UP).multiply(BigDecimal.valueOf(100))
                        : BigDecimal.ZERO;
                row.put("salePercent", percent);
                
                cumulativePercent = cumulativePercent.add(percent);
                row.put("cumulativePercent", cumulativePercent);
                row.put("isHeadSupplier", cumulativePercent.compareTo(new BigDecimal("80")) <= 0);
            }

            result.put("totalSaleAmount", totalSaleAmount);
            result.put("ranking", ranking);
            result.put("headSupplierCount", ranking.stream()
                    .filter(r -> Boolean.TRUE.equals(r.get("isHeadSupplier")))
                    .count());
            result.put("message", String.format("账期 %s 共 %d 家供应商，总销售额 %s 元，头部供应商（占80%%销售额）共 %d 家",
                    costPeriod, ranking.size(), formatMoney(totalSaleAmount),
                    ranking.stream().filter(r -> Boolean.TRUE.equals(r.get("isHeadSupplier"))).count()));

        } catch (Exception e) {
            log.error("获取供应商占比失败", e);
            result.put("success", false);
            result.put("error", e.getMessage());
        }

        return result;
    }

    // ==================== 药材销售分析 ====================

    @Tool(description = "获取药材销售排名。返回指定账期销售额最高的药材排名。参数：costPeriod-成本账期，topN-排名数量(默认10)")
    public Map<String, Object> getMedicineRanking(String costPeriod, String topN) {
        log.info("[VendorAnalysisTools] 获取药材销售排名: costPeriod={}, topN={}", costPeriod, topN);

        if (costPeriod == null || costPeriod.isEmpty()) {
            costPeriod = vendorRawBillMapper.getLatestPeriod();
        }

        int limit = topN != null && !topN.isEmpty() ? Integer.parseInt(topN) : 10;

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("success", true);
        result.put("costPeriod", costPeriod);

        try {
            List<Map<String, Object>> ranking = vendorRawBillMapper.medicineRanking(costPeriod, limit);

            result.put("ranking", ranking);
            result.put("totalMedicines", ranking.size());
            result.put("message", String.format("账期 %s 药材销售 TOP %d 已生成", costPeriod, limit));

        } catch (Exception e) {
            log.error("获取药材排名失败", e);
            result.put("success", false);
            result.put("error", e.getMessage());
        }

        return result;
    }

    @Tool(description = "获取剂型销售分布。返回不同剂型的销售额、订单数分布。参数：costPeriod-成本账期")
    public Map<String, Object> getFormDistribution(String costPeriod) {
        log.info("[VendorAnalysisTools] 获取剂型销售分布: costPeriod={}", costPeriod);

        if (costPeriod == null || costPeriod.isEmpty()) {
            costPeriod = vendorRawBillMapper.getLatestPeriod();
        }

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("success", true);
        result.put("costPeriod", costPeriod);

        try {
            List<Map<String, Object>> distribution = vendorRawBillMapper.formDistribution(costPeriod);

            // 计算总销售额和占比
            BigDecimal totalSaleAmount = distribution.stream()
                    .map(row -> toBigDecimal(row.get("totalSaleAmount")))
                    .reduce(BigDecimal.ZERO, BigDecimal::add);

            for (Map<String, Object> row : distribution) {
                BigDecimal saleAmount = toBigDecimal(row.get("totalSaleAmount"));
                BigDecimal percent = totalSaleAmount.compareTo(BigDecimal.ZERO) > 0
                        ? saleAmount.divide(totalSaleAmount, 4, RoundingMode.HALF_UP).multiply(BigDecimal.valueOf(100))
                        : BigDecimal.ZERO;
                row.put("salePercent", percent);
            }

            result.put("distribution", distribution);
            result.put("totalSaleAmount", totalSaleAmount);
            result.put("message", String.format("账期 %s 共 %d 种剂型，总销售额 %s 元",
                    costPeriod, distribution.size(), formatMoney(totalSaleAmount)));

        } catch (Exception e) {
            log.error("获取剂型分布失败", e);
            result.put("success", false);
            result.put("error", e.getMessage());
        }

        return result;
    }

    @Tool(description = "获取贵细药材分析。返回贵细药材的销售情况和成本分析。参数：costPeriod-成本账期")
    public Map<String, Object> getValuableMedicineAnalysis(String costPeriod) {
        log.info("[VendorAnalysisTools] 获取贵细药材分析: costPeriod={}", costPeriod);

        if (costPeriod == null || costPeriod.isEmpty()) {
            costPeriod = vendorRawBillMapper.getLatestPeriod();
        }

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("success", true);
        result.put("costPeriod", costPeriod);

        try {
            List<Map<String, Object>> analysis = vendorRawBillMapper.valuableMedicineAnalysis(costPeriod);

            BigDecimal totalSaleAmount = analysis.stream()
                    .map(row -> toBigDecimal(row.get("totalSaleAmount")))
                    .reduce(BigDecimal.ZERO, BigDecimal::add);

            BigDecimal totalCostAmount = analysis.stream()
                    .map(row -> toBigDecimal(row.get("totalCostAmount")))
                    .reduce(BigDecimal.ZERO, BigDecimal::add);

            int totalOrders = analysis.stream()
                    .mapToInt(row -> toInt(row.get("orderCount")))
                    .sum();

            result.put("valuableMedicines", analysis);
            result.put("medicineCount", analysis.size());
            result.put("totalSaleAmount", totalSaleAmount);
            result.put("totalCostAmount", totalCostAmount);
            result.put("totalOrders", totalOrders);
            result.put("message", String.format("账期 %s 共 %d 种贵细药材，销售额 %s 元，涉及 %d 笔订单",
                    costPeriod, analysis.size(), formatMoney(totalSaleAmount), totalOrders));

        } catch (Exception e) {
            log.error("获取贵细药材分析失败", e);
            result.put("success", false);
            result.put("error", e.getMessage());
        }

        return result;
    }

    // ==================== 成本毛利分析 ====================

    @Tool(description = "获取成本毛利分析。返回各供应商的成本、毛利、毛利率分析。参数：costPeriod-成本账期")
    public Map<String, Object> getGrossProfitAnalysis(String costPeriod) {
        long startTime = System.currentTimeMillis();
        log.info("[VendorAnalysisTools] 获取成本毛利分析: costPeriod={}", costPeriod);

        if (costPeriod == null || costPeriod.isEmpty()) {
            costPeriod = vendorRawBillMapper.getLatestPeriod();
        }

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("success", true);
        result.put("costPeriod", costPeriod);

        try {
            long queryStart = System.currentTimeMillis();
            List<Map<String, Object>> analysis = vendorRawBillMapper.grossProfitAnalysis(costPeriod);
            log.info("[VendorAnalysisTools] SQL查询耗时: {}ms, 返回{}条记录", 
                     System.currentTimeMillis() - queryStart, analysis.size());

            // 汇总统计
            BigDecimal totalSale = BigDecimal.ZERO;
            BigDecimal totalCost = BigDecimal.ZERO;
            BigDecimal totalProfit = BigDecimal.ZERO;

            for (Map<String, Object> row : analysis) {
                totalSale = totalSale.add(toBigDecimal(row.get("totalSaleAmount")));
                totalCost = totalCost.add(toBigDecimal(row.get("totalCostAmount")));
                totalProfit = totalProfit.add(toBigDecimal(row.get("grossProfit")));
            }

            // 毛利率分布统计
            long highProfitCount = analysis.stream()
                    .filter(r -> toBigDecimal(r.get("grossProfitRate")).compareTo(new BigDecimal("30")) > 0)
                    .count();
            long lowProfitCount = analysis.stream()
                    .filter(r -> toBigDecimal(r.get("grossProfitRate")).compareTo(new BigDecimal("10")) < 0)
                    .count();

            result.put("supplierAnalysis", analysis);
            result.put("supplierCount", analysis.size());
            result.put("totalSaleAmount", totalSale);
            result.put("totalCostAmount", totalCost);
            result.put("totalGrossProfit", totalProfit);
            result.put("overallGrossProfitRate", totalSale.compareTo(BigDecimal.ZERO) > 0
                    ? totalProfit.divide(totalSale, 4, RoundingMode.HALF_UP).multiply(BigDecimal.valueOf(100))
                    : BigDecimal.ZERO);
            result.put("highProfitSupplierCount", highProfitCount); // 毛利率>30%
            result.put("lowProfitSupplierCount", lowProfitCount);   // 毛利率<10%
            result.put("evidence", List.of(
                    metricRegistry.evidence("sale_amount", costPeriod, "getGrossProfitAnalysis", analysis.size()),
                    metricRegistry.evidence("cost_amount", costPeriod, "getGrossProfitAnalysis", analysis.size()),
                    metricRegistry.evidence("gross_profit", costPeriod, "getGrossProfitAnalysis", analysis.size()),
                    metricRegistry.evidence("gross_profit_rate", costPeriod, "getGrossProfitAnalysis", analysis.size())
            ));

            result.put("message", String.format("账期 %s 整体毛利率 %.2f%%，高毛利供应商 %d 家，低毛利供应商 %d 家",
                    costPeriod,
                    totalSale.compareTo(BigDecimal.ZERO) > 0
                            ? totalProfit.divide(totalSale, 4, RoundingMode.HALF_UP).multiply(BigDecimal.valueOf(100)).doubleValue()
                            : 0,
                    highProfitCount, lowProfitCount));

        } catch (Exception e) {
            log.error("获取成本毛利分析失败", e);
            result.put("success", false);
            result.put("error", e.getMessage());
        }

        log.info("[VendorAnalysisTools] getGrossProfitAnalysis 总耗时: {}ms", 
                 System.currentTimeMillis() - startTime);
        return result;
    }

    @Tool(description = "获取供应商药材毛利明细。返回指定供应商各药材的毛利详情。参数：costPeriod-成本账期，supplierId-供应商ID或名称")
    public Map<String, Object> getMedicineGrossProfit(String costPeriod, String supplierId) {
        log.info("[VendorAnalysisTools] 获取药材毛利明细: costPeriod={}, supplierId={}", costPeriod, supplierId);

        if (costPeriod == null || costPeriod.isEmpty()) {
            costPeriod = vendorRawBillMapper.getLatestPeriod();
        }

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("success", true);
        result.put("costPeriod", costPeriod);
        result.put("supplierId", supplierId);

        try {
            // 解析供应商ID
            Integer numericId = parseSupplierId(supplierId);
            if (numericId == null) {
                result.put("success", false);
                result.put("message", "无法识别供应商ID，请提供数字ID或先搜索供应商");
                return result;
            }

            List<Map<String, Object>> details = vendorRawBillMapper.medicineGrossProfit(
                    costPeriod, numericId);

            // 标记贵细药材
            for (Map<String, Object> row : details) {
                Integer isValuable = (Integer) row.get("isValuable");
                row.put("isValuableName", isValuable != null && isValuable == 1 ? "贵细" : "普通");
            }

            result.put("medicineDetails", details);
            result.put("medicineCount", details.size());
            result.put("message", String.format("供应商 %s 在账期 %s 共 %d 种药材的毛利明细",
                    supplierId, costPeriod, details.size()));

        } catch (Exception e) {
            log.error("获取药材毛利明细失败", e);
            result.put("success", false);
            result.put("error", e.getMessage());
        }

        return result;
    }

    // ==================== 综合分析 ====================

    @Tool(description = "获取月度销售总览。返回指定时间段内的月度销售汇总数据。参数：startPeriod-开始账期，endPeriod-结束账期")
    public Map<String, Object> getMonthlyOverview(String startPeriod, String endPeriod) {
        log.info("[VendorAnalysisTools] 获取月度销售总览: startPeriod={}, endPeriod={}", startPeriod, endPeriod);

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("success", true);
        result.put("startPeriod", startPeriod);
        result.put("endPeriod", endPeriod);

        try {
            List<Map<String, Object>> overview = vendorRawBillMapper.monthlyOverview(startPeriod, endPeriod);

            // 计算环比增长
            for (int i = 1; i < overview.size(); i++) {
                Map<String, Object> current = overview.get(i);
                Map<String, Object> previous = overview.get(i - 1);

                BigDecimal currentSale = toBigDecimal(current.get("totalSaleAmount"));
                BigDecimal previousSale = toBigDecimal(previous.get("totalSaleAmount"));

                if (previousSale.compareTo(BigDecimal.ZERO) > 0) {
                    BigDecimal growth = currentSale.subtract(previousSale)
                            .divide(previousSale, 4, RoundingMode.HALF_UP)
                            .multiply(BigDecimal.valueOf(100));
                    current.put("momGrowth", growth);
                }
            }

            result.put("monthlyData", overview);
            result.put("periodCount", overview.size());
            result.put("message", String.format("%s 至 %s 共 %d 个账期数据", startPeriod, endPeriod, overview.size()));

        } catch (Exception e) {
            log.error("获取月度总览失败", e);
            result.put("success", false);
            result.put("error", e.getMessage());
        }

        return result;
    }

    @Tool(description = "获取毛利异常预警。返回毛利率异常（<5%或>50%）的供应商列表。参数：costPeriod-成本账期")
    public Map<String, Object> getGrossProfitAnomaly(String costPeriod) {
        log.info("[VendorAnalysisTools] 获取毛利异常预警: costPeriod={}", costPeriod);

        if (costPeriod == null || costPeriod.isEmpty()) {
            costPeriod = vendorRawBillMapper.getLatestPeriod();
        }

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("success", true);
        result.put("costPeriod", costPeriod);

        try {
            List<Map<String, Object>> anomalyList = vendorRawBillMapper.grossProfitAnomaly(costPeriod);

            // 分类统计
            long lowProfitCount = anomalyList.stream()
                    .filter(r -> "LOW".equals(r.get("anomalyType")))
                    .count();
            long highProfitCount = anomalyList.stream()
                    .filter(r -> "HIGH".equals(r.get("anomalyType")))
                    .count();

            result.put("anomalyList", anomalyList);
            result.put("totalAnomalyCount", anomalyList.size());
            result.put("lowProfitCount", lowProfitCount);
            result.put("highProfitCount", highProfitCount);
            result.put("message", String.format("账期 %s 发现 %d 家毛利异常供应商，其中低毛利(<5%%) %d 家，高毛利(>50%%) %d 家",
                    costPeriod, anomalyList.size(), lowProfitCount, highProfitCount));

        } catch (Exception e) {
            log.error("获取毛利异常预警失败", e);
            result.put("success", false);
            result.put("error", e.getMessage());
        }

        return result;
    }

    @Tool(description = "获取供应商同比分析。返回与去年同期对比的供应商销售变化。参数：currentPeriod-当前账期，previousPeriod-去年同期账期")
    public Map<String, Object> getSupplierYoYComparison(String currentPeriod, String previousPeriod) {
        log.info("[VendorAnalysisTools] 获取供应商同比分析: currentPeriod={}, previousPeriod={}", currentPeriod, previousPeriod);

        if (currentPeriod == null || currentPeriod.isEmpty()) {
            currentPeriod = vendorRawBillMapper.getLatestPeriod();
        }

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("success", true);
        result.put("currentPeriod", currentPeriod);
        result.put("previousPeriod", previousPeriod);

        try {
            List<Map<String, Object>> comparison = vendorRawBillMapper.supplierYoYComparison(currentPeriod, previousPeriod);

            // 分类统计
            long newCount = comparison.stream().filter(r -> "NEW".equals(r.get("trendType"))).count();
            long lostCount = comparison.stream().filter(r -> "LOST".equals(r.get("trendType"))).count();
            long growthCount = comparison.stream().filter(r -> "GROWTH".equals(r.get("trendType"))).count();
            long declineCount = comparison.stream().filter(r -> "DECLINE".equals(r.get("trendType"))).count();
            long stableCount = comparison.stream().filter(r -> "STABLE".equals(r.get("trendType"))).count();

            result.put("comparisonList", comparison);
            result.put("supplierCount", comparison.size());
            result.put("newSupplierCount", newCount);
            result.put("lostSupplierCount", lostCount);
            result.put("growthSupplierCount", growthCount);
            result.put("declineSupplierCount", declineCount);
            result.put("stableSupplierCount", stableCount);
            result.put("message", String.format("同比分析：新增 %d 家，流失 %d 家，增长 %d 家，下降 %d 家，稳定 %d 家",
                    newCount, lostCount, growthCount, declineCount, stableCount));

        } catch (Exception e) {
            log.error("获取供应商同比分析失败", e);
            result.put("success", false);
            result.put("error", e.getMessage());
        }

        return result;
    }

    @Tool(description = "获取供应商画像。返回指定供应商的全维度汇总数据。参数：supplierId-供应商ID或供应商名称或编码，startPeriod-开始账期，endPeriod-结束账期")
    public Map<String, Object> getSupplierProfile(String supplierId, String startPeriod, String endPeriod) {
        log.info("[VendorAnalysisTools] 获取供应商画像: supplierId={}, startPeriod={}, endPeriod={}",
                supplierId, startPeriod, endPeriod);

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("success", true);
        result.put("supplierId", supplierId);

        try {
            // 尝试解析为数字ID，如果不是数字则按名称查询
            Integer numericId = null;
            String supplierNameOrId = supplierId;

            if (supplierId != null && !supplierId.isEmpty()) {
                try {
                    numericId = Integer.parseInt(supplierId);
                } catch (NumberFormatException e) {
                    // 不是数字，按名称/编码处理
                    log.debug("supplierId 不是数字，尝试按名称查询: {}", supplierId);
                }
            }

            Map<String, Object> profile = vendorRawBillMapper.supplierProfileByName(
                    numericId, supplierNameOrId, startPeriod, endPeriod);

            if (profile == null || profile.isEmpty()) {
                // 尝试模糊搜索
                List<Map<String, Object>> matches = vendorRawBillMapper.searchSupplier(supplierId);
                if (!matches.isEmpty()) {
                    result.put("success", false);
                    result.put("message", String.format("未找到'%s'的精确匹配，您是否要查询以下供应商？%s",
                            supplierId,
                            matches.stream()
                                    .map(m -> m.get("supplierName").toString())
                                    .collect(Collectors.joining("、"))));
                    result.put("suggestions", matches);
                } else {
                    result.put("success", false);
                    result.put("message", "未找到该供应商的数据，请检查供应商名称或ID是否正确");
                }
                return result;
            }

            // 解析供应商类型
            Integer supplierType = (Integer) profile.get("supplierType");
            if (supplierType != null) {
                profile.put("supplierTypeName", supplierType == 1 ? "自备厂商" : "煎药厂商");
            }

            result.put("profile", profile);
            result.put("message", String.format("供应商 %s 画像：期间 %s 至 %s，总销售额 %s 元，毛利率 %.2f%%",
                    profile.get("supplierName"), startPeriod, endPeriod,
                    formatMoney(toBigDecimal(profile.get("totalSaleAmount"))),
                    toBigDecimal(profile.get("avgGrossProfitRate"))));

        } catch (Exception e) {
            log.error("获取供应商画像失败", e);
            result.put("success", false);
            result.put("error", e.getMessage());
        }

        return result;
    }

    @Tool(description = "搜索供应商。根据名称或编码模糊搜索供应商，返回匹配的供应商列表。参数：keyword-供应商名称或编码关键词")
    public Map<String, Object> searchSupplier(String keyword) {
        log.info("[VendorAnalysisTools] 搜索供应商: keyword={}", keyword);

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("success", true);
        result.put("keyword", keyword);

        try {
            List<Map<String, Object>> suppliers = vendorRawBillMapper.searchSupplier(keyword);

            result.put("suppliers", suppliers);
            result.put("count", suppliers.size());
            result.put("message", String.format("找到 %d 个匹配'%s'的供应商", suppliers.size(), keyword));

        } catch (Exception e) {
            log.error("搜索供应商失败", e);
            result.put("success", false);
            result.put("error", e.getMessage());
        }

        return result;
    }

    @Tool(description = "获取药材成本波动。返回指定药材在一段时间内的成本价格变化趋势。参数：medicineId-药材ID，supplierId-供应商ID或名称，startPeriod-开始账期，endPeriod-结束账期")
    public Map<String, Object> getMedicineCostTrend(String medicineId, String supplierId, String startPeriod, String endPeriod) {
        log.info("[VendorAnalysisTools] 获取药材成本波动: medicineId={}, supplierId={}, startPeriod={}, endPeriod={}",
                medicineId, supplierId, startPeriod, endPeriod);

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("success", true);
        result.put("medicineId", medicineId);
        result.put("supplierId", supplierId);

        try {
            // 解析ID
            Integer numericSupplierId = parseSupplierId(supplierId);
            Integer numericMedicineId = parseId(medicineId, "药材ID");

            if (numericSupplierId == null) {
                result.put("success", false);
                result.put("message", "无法识别供应商ID，请提供数字ID");
                return result;
            }
            if (numericMedicineId == null) {
                result.put("success", false);
                result.put("message", "无法识别药材ID，请提供数字ID");
                return result;
            }

            List<Map<String, Object>> trend = vendorRawBillMapper.medicineCostTrend(
                    numericMedicineId, numericSupplierId, startPeriod, endPeriod);

            // 计算成本波动率
            if (trend.size() >= 2) {
                for (int i = 1; i < trend.size(); i++) {
                    Map<String, Object> current = trend.get(i);
                    Map<String, Object> previous = trend.get(i - 1);

                    BigDecimal currentCost = toBigDecimal(current.get("avgUnitCost"));
                    BigDecimal previousCost = toBigDecimal(previous.get("avgUnitCost"));

                    if (previousCost.compareTo(BigDecimal.ZERO) > 0) {
                        BigDecimal change = currentCost.subtract(previousCost)
                                .divide(previousCost, 4, RoundingMode.HALF_UP)
                                .multiply(BigDecimal.valueOf(100));
                        current.put("costChangeRate", change);

                        // 标记异常波动
                        if (change.abs().compareTo(new BigDecimal("20")) > 0) {
                            current.put("isAnomaly", true);
                        }
                    }
                }
            }

            result.put("trend", trend);
            result.put("periodCount", trend.size());
            result.put("message", String.format("药材 %s 成本趋势：期间 %s 至 %s 共 %d 个账期数据",
                    trend.isEmpty() ? "未知" : trend.get(0).get("medicineName"),
                    startPeriod, endPeriod, trend.size()));

        } catch (Exception e) {
            log.error("获取药材成本波动失败", e);
            result.put("success", false);
            result.put("error", e.getMessage());
        }

        return result;
    }

    @Tool(description = "获取供应商销售汇总（分页）。返回指定账期各供应商的销售额、订单数、毛利等数据。参数：costPeriod-成本账期，page-页码(从1开始)，pageSize-每页数量")
    public Map<String, Object> getSupplierSummaryPaged(String costPeriod, String page, String pageSize) {
        log.info("[VendorAnalysisTools] 获取供应商销售汇总(分页): costPeriod={}, page={}, pageSize={}", costPeriod, page, pageSize);

        if (costPeriod == null || costPeriod.isEmpty()) {
            costPeriod = vendorRawBillMapper.getLatestPeriod();
        }

        int pageNum = page != null && !page.isEmpty() ? Integer.parseInt(page) : 1;
        int size = pageSize != null && !pageSize.isEmpty() ? Integer.parseInt(pageSize) : 20;
        int offset = (pageNum - 1) * size;

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("success", true);
        result.put("costPeriod", costPeriod);
        result.put("page", pageNum);
        result.put("pageSize", size);

        try {
            List<Map<String, Object>> summary = vendorRawBillMapper.supplierSummaryPaged(costPeriod, offset, size);
            int total = vendorRawBillMapper.supplierSummaryCount(costPeriod);

            // 计算汇总统计
            BigDecimal totalSaleAmount = BigDecimal.ZERO;
            BigDecimal totalGrossProfit = BigDecimal.ZERO;
            int totalOrders = 0;

            for (Map<String, Object> row : summary) {
                BigDecimal saleAmount = toBigDecimal(row.get("totalSaleAmount"));
                BigDecimal grossProfit = toBigDecimal(row.get("totalGrossProfit"));
                totalSaleAmount = totalSaleAmount.add(saleAmount);
                totalGrossProfit = totalGrossProfit.add(grossProfit);
                totalOrders += toInt(row.get("orderCount"));
            }

            result.put("supplierDetails", summary);
            result.put("totalRecords", total);
            result.put("totalPages", (int) Math.ceil((double) total / size));
            result.put("currentPageSaleAmount", totalSaleAmount);
            result.put("currentPageGrossProfit", totalGrossProfit);
            result.put("message", String.format("账期 %s 第 %d 页，共 %d 条记录，本页销售额 %s 元",
                    costPeriod, pageNum, total, formatMoney(totalSaleAmount)));

        } catch (Exception e) {
            log.error("获取供应商汇总(分页)失败", e);
            result.put("success", false);
            result.put("error", e.getMessage());
        }

        return result;
    }

    @Tool(description = "获取可用账期列表。返回系统中有数据的账期列表，用于选择分析时间范围。")
    public Map<String, Object> getAvailablePeriods() {
        log.info("[VendorAnalysisTools] 获取可用账期列表");

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("success", true);

        try {
            List<String> periods = vendorRawBillMapper.getAvailablePeriods();
            String latestPeriod = vendorRawBillMapper.getLatestPeriod();

            result.put("periods", periods);
            result.put("latestPeriod", latestPeriod);
            result.put("totalCount", periods.size());
            result.put("message", String.format("可用账期共 %d 个，最新账期: %s", periods.size(), latestPeriod));

        } catch (Exception e) {
            log.error("获取账期列表失败", e);
            result.put("success", false);
            result.put("error", e.getMessage());
        }

        return result;
    }

    // ==================== 半月毛利对比分析 ====================

    @Tool(description = "获取供应商半月毛利对比分析。对比各供应商在指定月份上半月(1-15日)和下半月(16日-月底)的毛利变化。参数：costPeriod-成本账期(格式:2026-02)，不传则使用最新账期")
    public Map<String, Object> getHalfMonthGrossProfitComparison(String costPeriod) {
        long startTime = System.currentTimeMillis();
        log.info("[VendorAnalysisTools] 获取供应商半月毛利对比分析: costPeriod={}", costPeriod);

        if (costPeriod == null || costPeriod.isEmpty()) {
            costPeriod = vendorRawBillMapper.getLatestPeriod();
        }

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("success", true);
        result.put("costPeriod", costPeriod);
        result.put("queryTime", LocalDate.now().toString());

        try {
            // 获取整体半月汇总
            long queryStart = System.currentTimeMillis();
            Map<String, Object> overallSummary = vendorRawBillMapper.overallHalfMonthSummary(costPeriod);
            log.info("[VendorAnalysisTools] overallHalfMonthSummary SQL耗时: {}ms",
                     System.currentTimeMillis() - queryStart);

            // 获取各供应商半月对比数据
            queryStart = System.currentTimeMillis();
            List<Map<String, Object>> supplierData = vendorRawBillMapper.supplierHalfMonthGrossProfit(costPeriod);
            log.info("[VendorAnalysisTools] supplierHalfMonthGrossProfit SQL耗时: {}ms, 返回{}条记录",
                     System.currentTimeMillis() - queryStart, supplierData.size());

            // 计算各供应商毛利率变化和环比
            for (Map<String, Object> row : supplierData) {
                BigDecimal firstHalfSale = toBigDecimal(row.get("firstHalfSaleAmount"));
                BigDecimal firstHalfProfit = toBigDecimal(row.get("firstHalfGrossProfit"));
                BigDecimal secondHalfSale = toBigDecimal(row.get("secondHalfSaleAmount"));
                BigDecimal secondHalfProfit = toBigDecimal(row.get("secondHalfGrossProfit"));

                // 上半月毛利率
                BigDecimal firstHalfRate = firstHalfSale.compareTo(BigDecimal.ZERO) > 0
                        ? firstHalfProfit.divide(firstHalfSale, 4, RoundingMode.HALF_UP).multiply(BigDecimal.valueOf(100))
                        : BigDecimal.ZERO;
                row.put("firstHalfGrossProfitRate", firstHalfRate);

                // 下半月毛利率
                BigDecimal secondHalfRate = secondHalfSale.compareTo(BigDecimal.ZERO) > 0
                        ? secondHalfProfit.divide(secondHalfSale, 4, RoundingMode.HALF_UP).multiply(BigDecimal.valueOf(100))
                        : BigDecimal.ZERO;
                row.put("secondHalfGrossProfitRate", secondHalfRate);

                // 毛利变化额
                BigDecimal profitChange = secondHalfProfit.subtract(firstHalfProfit);
                row.put("grossProfitChange", profitChange);

                // 毛利率变化
                BigDecimal rateChange = secondHalfRate.subtract(firstHalfRate);
                row.put("grossProfitRateChange", rateChange);

                // 毛利环比增长率
                if (firstHalfProfit.compareTo(BigDecimal.ZERO) > 0) {
                    BigDecimal growthRate = profitChange.divide(firstHalfProfit, 4, RoundingMode.HALF_UP)
                            .multiply(BigDecimal.valueOf(100));
                    row.put("grossProfitGrowthRate", growthRate);
                } else if (secondHalfProfit.compareTo(BigDecimal.ZERO) > 0) {
                    row.put("grossProfitGrowthRate", new BigDecimal("100")); // 从0到有值
                } else {
                    row.put("grossProfitGrowthRate", BigDecimal.ZERO);
                }

                // 标记变化趋势
                if (profitChange.compareTo(BigDecimal.ZERO) > 0) {
                    row.put("trend", "UP");
                } else if (profitChange.compareTo(BigDecimal.ZERO) < 0) {
                    row.put("trend", "DOWN");
                } else {
                    row.put("trend", "STABLE");
                }
            }

            // 计算整体数据
            BigDecimal firstHalfTotalSale = toBigDecimal(overallSummary.get("firstHalfSaleAmount"));
            BigDecimal firstHalfTotalProfit = toBigDecimal(overallSummary.get("firstHalfGrossProfit"));
            BigDecimal secondHalfTotalSale = toBigDecimal(overallSummary.get("secondHalfSaleAmount"));
            BigDecimal secondHalfTotalProfit = toBigDecimal(overallSummary.get("secondHalfGrossProfit"));

            // 整体毛利率
            BigDecimal firstHalfOverallRate = firstHalfTotalSale.compareTo(BigDecimal.ZERO) > 0
                    ? firstHalfTotalProfit.divide(firstHalfTotalSale, 4, RoundingMode.HALF_UP).multiply(BigDecimal.valueOf(100))
                    : BigDecimal.ZERO;
            BigDecimal secondHalfOverallRate = secondHalfTotalSale.compareTo(BigDecimal.ZERO) > 0
                    ? secondHalfTotalProfit.divide(secondHalfTotalSale, 4, RoundingMode.HALF_UP).multiply(BigDecimal.valueOf(100))
                    : BigDecimal.ZERO;

            // 统计分类
            long upCount = supplierData.stream().filter(r -> "UP".equals(r.get("trend"))).count();
            long downCount = supplierData.stream().filter(r -> "DOWN".equals(r.get("trend"))).count();
            long stableCount = supplierData.stream().filter(r -> "STABLE".equals(r.get("trend"))).count();

            // 显著变化供应商（毛利变化超过1000元或毛利率变化超过5%）
            List<Map<String, Object>> significantChanges = supplierData.stream()
                    .filter(r -> {
                        BigDecimal change = toBigDecimal(r.get("grossProfitChange"));
                        BigDecimal rateChange = toBigDecimal(r.get("grossProfitRateChange"));
                        return change.abs().compareTo(new BigDecimal("1000")) > 0
                                || rateChange.abs().compareTo(new BigDecimal("5")) > 0;
                    })
                    .collect(Collectors.toList());

            // 构建整体汇总数据
            Map<String, Object> overallSummaryMap = new LinkedHashMap<>();
            overallSummaryMap.put("firstHalfSaleAmount", firstHalfTotalSale);
            overallSummaryMap.put("firstHalfGrossProfit", firstHalfTotalProfit);
            overallSummaryMap.put("firstHalfGrossProfitRate", firstHalfOverallRate);
            overallSummaryMap.put("firstHalfOrderCount", overallSummary.get("firstHalfOrderCount"));
            overallSummaryMap.put("firstHalfSupplierCount", overallSummary.get("firstHalfSupplierCount"));
            overallSummaryMap.put("secondHalfSaleAmount", secondHalfTotalSale);
            overallSummaryMap.put("secondHalfGrossProfit", secondHalfTotalProfit);
            overallSummaryMap.put("secondHalfGrossProfitRate", secondHalfOverallRate);
            overallSummaryMap.put("secondHalfOrderCount", overallSummary.get("secondHalfOrderCount"));
            overallSummaryMap.put("secondHalfSupplierCount", overallSummary.get("secondHalfSupplierCount"));
            overallSummaryMap.put("totalGrossProfitChange", secondHalfTotalProfit.subtract(firstHalfTotalProfit));
            overallSummaryMap.put("totalGrossProfitRateChange", secondHalfOverallRate.subtract(firstHalfOverallRate));
            result.put("overallSummary", overallSummaryMap);

            result.put("supplierComparison", supplierData);
            result.put("supplierCount", supplierData.size());
            result.put("upCount", upCount);
            result.put("downCount", downCount);
            result.put("stableCount", stableCount);
            result.put("significantChangeCount", significantChanges.size());
            result.put("significantChanges", significantChanges);

            result.put("message", String.format(
                    "账期 %s 半月毛利对比：上半月毛利 %s 元(毛利率%.2f%%)，下半月毛利 %s 元(毛利率%.2f%%)，" +
                    "毛利变化 %s 元。%d 家供应商毛利上升，%d 家下降。显著变化供应商 %d 家。",
                    costPeriod,
                    formatMoney(firstHalfTotalProfit), firstHalfOverallRate.doubleValue(),
                    formatMoney(secondHalfTotalProfit), secondHalfOverallRate.doubleValue(),
                    formatMoney(secondHalfTotalProfit.subtract(firstHalfTotalProfit)),
                    upCount, downCount, significantChanges.size()));

        } catch (Exception e) {
            log.error("获取半月毛利对比分析失败", e);
            result.put("success", false);
            result.put("error", e.getMessage());
        }

        log.info("[VendorAnalysisTools] getHalfMonthGrossProfitComparison 总耗时: {}ms",
                 System.currentTimeMillis() - startTime);
        return result;
    }

    @Tool(description = "获取指定供应商半月毛利对比详情。返回指定供应商在指定月份上半月和下半月的毛利变化详情，包括各药材的毛利对比。参数：costPeriod-成本账期，supplierId-供应商ID或名称")
    public Map<String, Object> getSupplierHalfMonthGrossProfitDetail(String costPeriod, String supplierId) {
        log.info("[VendorAnalysisTools] 获取供应商半月毛利对比详情: costPeriod={}, supplierId={}", costPeriod, supplierId);

        if (costPeriod == null || costPeriod.isEmpty()) {
            costPeriod = vendorRawBillMapper.getLatestPeriod();
        }

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("success", true);
        result.put("costPeriod", costPeriod);
        result.put("supplierId", supplierId);

        try {
            // 解析供应商ID
            Integer numericId = parseSupplierId(supplierId);
            if (numericId == null) {
                result.put("success", false);
                result.put("message", "无法识别供应商ID，请提供数字ID或先搜索供应商");
                return result;
            }

            // 获取供应商半月汇总数据
            Map<String, Object> supplierSummary = vendorRawBillMapper.supplierHalfMonthGrossProfitById(costPeriod, numericId);
            if (supplierSummary == null || supplierSummary.isEmpty()) {
                result.put("success", false);
                result.put("message", String.format("未找到供应商 %s 在账期 %s 的数据", supplierId, costPeriod));
                return result;
            }

            // 计算毛利率和变化
            BigDecimal firstHalfSale = toBigDecimal(supplierSummary.get("firstHalfSaleAmount"));
            BigDecimal firstHalfProfit = toBigDecimal(supplierSummary.get("firstHalfGrossProfit"));
            BigDecimal secondHalfSale = toBigDecimal(supplierSummary.get("secondHalfSaleAmount"));
            BigDecimal secondHalfProfit = toBigDecimal(supplierSummary.get("secondHalfGrossProfit"));

            BigDecimal firstHalfRate = firstHalfSale.compareTo(BigDecimal.ZERO) > 0
                    ? firstHalfProfit.divide(firstHalfSale, 4, RoundingMode.HALF_UP).multiply(BigDecimal.valueOf(100))
                    : BigDecimal.ZERO;
            BigDecimal secondHalfRate = secondHalfSale.compareTo(BigDecimal.ZERO) > 0
                    ? secondHalfProfit.divide(secondHalfSale, 4, RoundingMode.HALF_UP).multiply(BigDecimal.valueOf(100))
                    : BigDecimal.ZERO;

            supplierSummary.put("firstHalfGrossProfitRate", firstHalfRate);
            supplierSummary.put("secondHalfGrossProfitRate", secondHalfRate);
            supplierSummary.put("grossProfitChange", secondHalfProfit.subtract(firstHalfProfit));
            supplierSummary.put("grossProfitRateChange", secondHalfRate.subtract(firstHalfRate));

            // 获取各药材半月对比数据
            List<Map<String, Object>> medicineData = vendorRawBillMapper.supplierMedicineHalfMonthGrossProfit(costPeriod, numericId);

            // 计算各药材毛利率变化
            for (Map<String, Object> row : medicineData) {
                BigDecimal medFirstHalfSale = toBigDecimal(row.get("firstHalfSaleAmount"));
                BigDecimal medFirstHalfProfit = toBigDecimal(row.get("firstHalfGrossProfit"));
                BigDecimal medSecondHalfSale = toBigDecimal(row.get("secondHalfSaleAmount"));
                BigDecimal medSecondHalfProfit = toBigDecimal(row.get("secondHalfGrossProfit"));

                BigDecimal medFirstRate = medFirstHalfSale.compareTo(BigDecimal.ZERO) > 0
                        ? medFirstHalfProfit.divide(medFirstHalfSale, 4, RoundingMode.HALF_UP).multiply(BigDecimal.valueOf(100))
                        : BigDecimal.ZERO;
                BigDecimal medSecondRate = medSecondHalfSale.compareTo(BigDecimal.ZERO) > 0
                        ? medSecondHalfProfit.divide(medSecondHalfSale, 4, RoundingMode.HALF_UP).multiply(BigDecimal.valueOf(100))
                        : BigDecimal.ZERO;

                row.put("firstHalfGrossProfitRate", medFirstRate);
                row.put("secondHalfGrossProfitRate", medSecondRate);
                row.put("grossProfitChange", medSecondHalfProfit.subtract(medFirstHalfProfit));
                row.put("grossProfitRateChange", medSecondRate.subtract(medFirstRate));

                // 标记贵细药材
                Integer isValuable = (Integer) row.get("isValuable");
                row.put("isValuableName", isValuable != null && isValuable == 1 ? "贵细" : "普通");
            }

            // 找出毛利变化最大的药材
            List<Map<String, Object>> topIncreaseMedicines = medicineData.stream()
                    .filter(r -> toBigDecimal(r.get("grossProfitChange")).compareTo(BigDecimal.ZERO) > 0)
                    .sorted((a, b) -> toBigDecimal(b.get("grossProfitChange")).compareTo(toBigDecimal(a.get("grossProfitChange"))))
                    .limit(5)
                    .collect(Collectors.toList());

            List<Map<String, Object>> topDecreaseMedicines = medicineData.stream()
                    .filter(r -> toBigDecimal(r.get("grossProfitChange")).compareTo(BigDecimal.ZERO) < 0)
                    .sorted((a, b) -> toBigDecimal(a.get("grossProfitChange")).compareTo(toBigDecimal(b.get("grossProfitChange"))))
                    .limit(5)
                    .collect(Collectors.toList());

            result.put("supplierSummary", supplierSummary);
            result.put("medicineComparison", medicineData);
            result.put("medicineCount", medicineData.size());
            result.put("topIncreaseMedicines", topIncreaseMedicines);
            result.put("topDecreaseMedicines", topDecreaseMedicines);

            result.put("message", String.format(
                    "供应商 %s 在账期 %s 半月毛利对比：上半月毛利 %s 元(%.2f%%)，下半月毛利 %s 元(%.2f%%)，变化 %s 元。共 %d 种药材。",
                    supplierSummary.get("supplierName"), costPeriod,
                    formatMoney(firstHalfProfit), firstHalfRate.doubleValue(),
                    formatMoney(secondHalfProfit), secondHalfRate.doubleValue(),
                    formatMoney(secondHalfProfit.subtract(firstHalfProfit)),
                    medicineData.size()));

        } catch (Exception e) {
            log.error("获取供应商半月毛利对比详情失败", e);
            result.put("success", false);
            result.put("error", e.getMessage());
        }

        return result;
    }

    @Tool(description = "获取毛利变化TOP供应商。返回下半月比上半月毛利增长或下降最大的供应商排名。参数：costPeriod-成本账期，topN-排名数量(默认10)")
    public Map<String, Object> getTopGrossProfitChangeSuppliers(String costPeriod, String topN) {
        log.info("[VendorAnalysisTools] 获取毛利变化TOP供应商: costPeriod={}, topN={}", costPeriod, topN);

        if (costPeriod == null || costPeriod.isEmpty()) {
            costPeriod = vendorRawBillMapper.getLatestPeriod();
        }

        int limit = topN != null && !topN.isEmpty() ? Integer.parseInt(topN) : 10;

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("success", true);
        result.put("costPeriod", costPeriod);

        try {
            // 获取毛利增长TOP供应商
            List<Map<String, Object>> topIncrease = vendorRawBillMapper.topGrossProfitChangeSuppliers(costPeriod, limit);

            // 计算毛利率
            for (Map<String, Object> row : topIncrease) {
                BigDecimal firstHalfProfit = toBigDecimal(row.get("firstHalfGrossProfit"));
                BigDecimal secondHalfProfit = toBigDecimal(row.get("secondHalfGrossProfit"));
                BigDecimal firstHalfSale = toBigDecimal(row.get("firstHalfSaleAmount"));
                BigDecimal secondHalfSale = toBigDecimal(row.get("secondHalfSaleAmount"));
                BigDecimal change = toBigDecimal(row.get("grossProfitChange"));

                // 毛利环比增长率
                if (firstHalfProfit.compareTo(BigDecimal.ZERO) > 0) {
                    row.put("growthRate", change.divide(firstHalfProfit, 4, RoundingMode.HALF_UP)
                            .multiply(BigDecimal.valueOf(100)));
                } else if (secondHalfProfit.compareTo(BigDecimal.ZERO) > 0) {
                    row.put("growthRate", new BigDecimal("100"));
                } else {
                    row.put("growthRate", BigDecimal.ZERO);
                }
            }

            // 分离增长和下降
            List<Map<String, Object>> increaseList = topIncrease.stream()
                    .filter(r -> toBigDecimal(r.get("grossProfitChange")).compareTo(BigDecimal.ZERO) > 0)
                    .collect(Collectors.toList());

            List<Map<String, Object>> decreaseList = topIncrease.stream()
                    .filter(r -> toBigDecimal(r.get("grossProfitChange")).compareTo(BigDecimal.ZERO) < 0)
                    .collect(Collectors.toList());

            result.put("topIncreaseSuppliers", increaseList);
            result.put("topDecreaseSuppliers", decreaseList);
            result.put("message", String.format("账期 %s 毛利增长TOP供应商 %d 家，下降TOP供应商 %d 家",
                    costPeriod, increaseList.size(), decreaseList.size()));

        } catch (Exception e) {
            log.error("获取毛利变化TOP供应商失败", e);
            result.put("success", false);
            result.put("error", e.getMessage());
        }

        return result;
    }

    // ==================== 辅助方法 ====================

    private BigDecimal toBigDecimal(Object value) {
        if (value == null) {
            return BigDecimal.ZERO;
        }
        if (value instanceof BigDecimal) {
            return (BigDecimal) value;
        }
        try {
            return new BigDecimal(value.toString());
        } catch (Exception e) {
            return BigDecimal.ZERO;
        }
    }

    private int toInt(Object value) {
        if (value == null) {
            return 0;
        }
        if (value instanceof Number) {
            return ((Number) value).intValue();
        }
        try {
            return Integer.parseInt(value.toString());
        } catch (Exception e) {
            return 0;
        }
    }

    private String formatMoney(BigDecimal amount) {
        if (amount == null) {
            return "0";
        }
        return String.format("%,.2f", amount);
    }

    /**
     * 解析供应商ID
     * 支持数字ID或名称，如果是名称则尝试查找对应的数字ID
     */
    private Integer parseSupplierId(String supplierId) {
        if (supplierId == null || supplierId.isEmpty()) {
            return null;
        }

        // 尝试直接解析为数字
        try {
            return Integer.parseInt(supplierId);
        } catch (NumberFormatException e) {
            // 不是数字，尝试按名称查找
            Map<String, Object> supplier = vendorRawBillMapper.findSupplierByName(supplierId);
            if (supplier != null && supplier.get("supplierId") != null) {
                Object id = supplier.get("supplierId");
                if (id instanceof Number) {
                    return ((Number) id).intValue();
                }
                try {
                    return Integer.parseInt(id.toString());
                } catch (NumberFormatException ex) {
                    return null;
                }
            }
            return null;
        }
    }

    /**
     * 解析通用ID
     */
    private Integer parseId(String id, String fieldName) {
        if (id == null || id.isEmpty()) {
            return null;
        }
        try {
            return Integer.parseInt(id);
        } catch (NumberFormatException e) {
            log.warn("{} 不是有效的数字ID: {}", fieldName, id);
            return null;
        }
    }
}
