package com.finance.agent.service.agent.tools;

import com.alibaba.excel.EasyExcel;
import com.alibaba.excel.ExcelWriter;
import com.alibaba.excel.write.metadata.WriteSheet;
import com.finance.agent.service.agent.governance.ToolGovernanceService;
import com.finance.agent.service.agent.governance.ToolRiskLevel;
import com.finance.agent.service.entity.VendorRawBillExport;
import com.finance.agent.service.mapper.VendorRawBillMapper;
import org.springframework.ai.tool.annotation.Tool;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.io.File;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.*;

/**
 * 供应商数据导出工具集
 *
 * 使用阿里巴巴 EasyExcel 实现数据导出
 * 支持百万级数据分批查询、流式写入
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class VendorExportTools {

    private final VendorRawBillMapper vendorRawBillMapper;
    private final ToolGovernanceService toolGovernanceService;

    /**
     * 默认导出目录
     */
    private static final String EXPORT_DIR = System.getProperty("user.home") + "/finance-exports";

    /**
     * 最大导出记录数（支持百万级）
     */
    private static final int MAX_EXPORT_LIMIT = 1_000_000;

    /**
     * 每批查询数量（控制内存占用）
     */
    private static final int BATCH_SIZE = 10_000;

    /**
     * 按账期日期查询供应商原始账单数据并导出为Excel
     *
     * @param costDayPeriod 账期日期，格式：yyyy-MM-dd，如：2026-02-10
     * @return 导出结果信息
     */
    @Tool(description = "按账期日期查询供应商原始账单数据并导出为Excel文件。参数：costDayPeriod-账期日期，格式yyyy-MM-dd，如2026-02-10")
    public Map<String, Object> exportVendorRawBillByDate(String costDayPeriod) {
        log.info("[VendorExportTools] 开始导出账期日期为 {} 的供应商原始账单数据", costDayPeriod);

        Map<String, Object> result = new HashMap<>();
        var blocked = toolGovernanceService.blockedResult("exportVendorRawBillByDate", ToolRiskLevel.EXPORT);
        if (blocked.isPresent()) {
            return blocked.get();
        }

        try {
            // 参数校验
            if (costDayPeriod == null || costDayPeriod.trim().isEmpty()) {
                result.put("success", false);
                result.put("message", "账期日期不能为空");
                return result;
            }

            // 验证日期格式
            LocalDate date;
            try {
                date = LocalDate.parse(costDayPeriod, DateTimeFormatter.ISO_LOCAL_DATE);
            } catch (Exception e) {
                result.put("success", false);
                result.put("message", "日期格式错误，请使用 yyyy-MM-dd 格式，如：2026-02-10");
                return result;
            }

            // 查询数据量
            int totalCount = vendorRawBillMapper.countByCostDayPeriod(costDayPeriod);
            log.info("[VendorExportTools] 账期日期 {} 共有 {} 条记录", costDayPeriod, totalCount);

            if (totalCount == 0) {
                result.put("success", true);
                result.put("message", String.format("账期日期 %s 没有数据记录", costDayPeriod));
                result.put("recordCount", 0);
                result.put("filePath", null);
                return result;
            }

            // 检查数据量是否超过限制
            if (totalCount > MAX_EXPORT_LIMIT) {
                result.put("success", false);
                result.put("message", String.format("数据量 %d 超过最大导出限制 %d，请联系管理员", totalCount, MAX_EXPORT_LIMIT));
                return result;
            }

            // 创建导出目录
            File exportDir = new File(EXPORT_DIR);
            if (!exportDir.exists()) {
                exportDir.mkdirs();
                log.info("[VendorExportTools] 创建导出目录: {}", EXPORT_DIR);
            }

            // 生成文件名
            String fileName = String.format("vendor_raw_bill_%s_%s.xlsx",
                    costDayPeriod.replace("-", ""),
                    System.currentTimeMillis());
            String filePath = EXPORT_DIR + File.separator + fileName;

            // 使用分批查询 + 流式写入导出
            long exportedCount = exportWithStreaming(costDayPeriod, totalCount, filePath);

            result.put("success", true);
            result.put("message", String.format("成功导出 %d 条记录到文件: %s", exportedCount, filePath));
            result.put("recordCount", exportedCount);
            result.put("filePath", filePath);
            result.put("fileName", fileName);
            result.put("exportDate", LocalDate.now().toString());

            log.info("[VendorExportTools] 导出完成: {}, 共导出 {} 条记录", filePath, exportedCount);

        } catch (Exception e) {
            log.error("[VendorExportTools] 导出失败", e);
            result.put("success", false);
            result.put("message", "导出失败: " + e.getMessage());
            result.put("error", e.getClass().getSimpleName());
        }

        return result;
    }

    /**
     * 分批查询 + 流式写入导出（支持百万级数据）
     *
     * @param costDayPeriod 账期日期
     * @param totalCount    总数据量
     * @param filePath      导出文件路径
     * @return 实际导出数量
     */
    private long exportWithStreaming(String costDayPeriod, int totalCount, String filePath) {
        ExcelWriter excelWriter = null;
        long exportedCount = 0;
        long startTime = System.currentTimeMillis();

        try {
            // 获取ID范围
            Map<String, Object> idRange = vendorRawBillMapper.getIdRangeByCostDayPeriod(costDayPeriod);
            if (idRange == null || idRange.get("minId") == null) {
                log.warn("[VendorExportTools] 无法获取ID范围");
                return 0;
            }

            long minId = getLongValue(idRange, "minId") - 1; // 从最小ID之前开始
            long maxId = getLongValue(idRange, "maxId");

            log.info("[VendorExportTools] ID范围: {} - {}, 预计分 {} 批导出", minId, maxId, (totalCount / BATCH_SIZE) + 1);

            // 创建 ExcelWriter（流式写入）
            excelWriter = EasyExcel.write(filePath, VendorRawBillExport.class).build();
            WriteSheet writeSheet = EasyExcel.writerSheet("供应商账单数据").build();

            int batchNo = 0;
            int lastProgressLog = 0;

            // 分批查询并写入
            while (true) {
                batchNo++;

                // 按ID范围分批查询
                List<Map<String, Object>> batchData = vendorRawBillMapper.queryByCostDayPeriodWithIdRange(
                        costDayPeriod, minId, maxId, BATCH_SIZE);

                if (batchData == null || batchData.isEmpty()) {
                    log.info("[VendorExportTools] 第 {} 批查询无数据，导出结束", batchNo);
                    break;
                }

                // 更新 minId 为当前批次最后一条记录的ID
                Map<String, Object> lastRow = batchData.get(batchData.size() - 1);
                minId = getLongValue(lastRow, "id");

                // 转换并写入
                List<VendorRawBillExport> exportList = convertToExportList(batchData);
                excelWriter.write(exportList, writeSheet);

                exportedCount += batchData.size();

                // 每隔10%打印一次进度
                int progress = (int) (exportedCount * 100.0 / totalCount);
                if (progress >= lastProgressLog + 10) {
                    lastProgressLog = progress / 10 * 10;
                    log.info("[VendorExportTools] 导出进度: {}%, 已导出 {}/{} 条",
                            lastProgressLog, exportedCount, totalCount);
                }

                // 如果本批次数据少于BATCH_SIZE，说明已经查完
                if (batchData.size() < BATCH_SIZE) {
                    log.info("[VendorExportTools] 第 {} 批数据量 {} 小于批次大小 {}, 导出结束",
                            batchNo, batchData.size(), BATCH_SIZE);
                    break;
                }
            }

            long elapsed = System.currentTimeMillis() - startTime;
            log.info("[VendorExportTools] 导出耗时: {} ms, 平均速度: {} 条/秒",
                    elapsed, elapsed > 0 ? (exportedCount * 1000L / elapsed) : 0);

        } finally {
            // 确保关闭 ExcelWriter
            if (excelWriter != null) {
                excelWriter.finish();
            }
        }

        return exportedCount;
    }

    /**
     * 从Map中获取Long值
     */
    private long getLongValue(Map<String, Object> map, String key) {
        Object value = map.get(key);
        if (value == null) return 0L;
        if (value instanceof Long) return (Long) value;
        if (value instanceof Number) return ((Number) value).longValue();
        try {
            return Long.parseLong(value.toString());
        } catch (Exception e) {
            return 0L;
        }
    }

    /**
     * 查询账期日期的数据统计信息（不导出）
     *
     * @param costDayPeriod 账期日期，格式：yyyy-MM-dd
     * @return 统计信息
     */
    @Tool(description = "查询指定账期日期的供应商原始账单数据统计信息（不导出文件）。参数：costDayPeriod-账期日期，格式yyyy-MM-dd")
    public Map<String, Object> queryVendorRawBillStats(String costDayPeriod) {
        log.info("[VendorExportTools] 查询账期日期 {} 的数据统计", costDayPeriod);

        Map<String, Object> result = new HashMap<>();

        try {
            // 参数校验
            if (costDayPeriod == null || costDayPeriod.trim().isEmpty()) {
                result.put("success", false);
                result.put("message", "账期日期不能为空");
                return result;
            }

            // 查询数据量
            int totalCount = vendorRawBillMapper.countByCostDayPeriod(costDayPeriod);

            result.put("success", true);
            result.put("costDayPeriod", costDayPeriod);
            result.put("totalCount", totalCount);
            result.put("canExport", totalCount <= MAX_EXPORT_LIMIT);
            result.put("maxExportLimit", MAX_EXPORT_LIMIT);

            if (totalCount == 0) {
                result.put("message", String.format("账期日期 %s 没有数据记录", costDayPeriod));
            } else if (totalCount > MAX_EXPORT_LIMIT) {
                result.put("message", String.format("账期日期 %s 共有 %d 条记录，超过导出限制", costDayPeriod, totalCount));
            } else {
                result.put("message", String.format("账期日期 %s 共有 %d 条记录，可以导出", costDayPeriod, totalCount));
            }

        } catch (Exception e) {
            log.error("[VendorExportTools] 查询统计失败", e);
            result.put("success", false);
            result.put("message", "查询失败: " + e.getMessage());
        }

        return result;
    }

    /**
     * 转换为导出实体列表
     */
    private List<VendorRawBillExport> convertToExportList(List<Map<String, Object>> dataList) {
        List<VendorRawBillExport> exportList = new ArrayList<>(dataList.size());

        for (Map<String, Object> row : dataList) {
            VendorRawBillExport export = new VendorRawBillExport();

            export.setId(getLong(row, "id"));
            export.setOrderid(getString(row, "orderid"));
            export.setTypeName(getString(row, "typeName"));
            export.setDecoctionName(getString(row, "decoctionName"));
            export.setUserName(getString(row, "userName"));
            export.setPatientName(getString(row, "patientName"));
            export.setTimePay(getString(row, "timePay"));
            export.setAmount(getInteger(row, "amount"));
            export.setCode(getString(row, "code"));
            export.setMedicineName(getString(row, "medicineName"));
            export.setQuantity(getBigDecimal(row, "quantity"));
            export.setUnit(getString(row, "unit"));
            export.setActualSalePrice(getBigDecimal(row, "actualSalePrice"));
            export.setTotalSaleMoney(getBigDecimal(row, "totalSaleMoney"));
            export.setMedicineAmount(getBigDecimal(row, "medicineAmount"));
            export.setSalePrice(getBigDecimal(row, "salePrice"));
            export.setSupplyPrice(getBigDecimal(row, "supplyPrice"));
            export.setPriceSupply(getBigDecimal(row, "priceSupply"));
            export.setPrice(getBigDecimal(row, "price"));
            export.setSupplierId(getInteger(row, "supplierId"));
            export.setSupplierName(getString(row, "supplierName"));
            export.setSupplierCaption(getString(row, "supplierCaption"));
            export.setSupplierGid(getInteger(row, "supplierGid"));
            export.setSelfType(getInteger(row, "selfType"));
            export.setMedicineId(getInteger(row, "medicineId"));
            export.setIsValuable(getInteger(row, "isValuable"));
            export.setIsValuableSettle(getInteger(row, "isValuableSettle"));
            export.setReceiverName(getString(row, "receiverName"));
            export.setReceiverPhone(getString(row, "receiverPhone"));
            export.setReceiverProvinceName(getString(row, "receiverProvinceName"));
            export.setReceiverCityName(getString(row, "receiverCityName"));
            export.setReceiverRegionName(getString(row, "receiverRegionName"));
            export.setReceiverStreetaddr(getString(row, "receiverStreetaddr"));
            export.setStatusPay(getInteger(row, "statusPay"));
            export.setIsShip(getInteger(row, "isShip"));
            export.setVerifyStatus(getInteger(row, "verifyStatus"));
            export.setNotes(getString(row, "notes"));
            export.setTags(getString(row, "tags"));
            export.setCostPeriod(getString(row, "costPeriod"));
            export.setCostDayPeriod(getString(row, "costDayPeriod"));
            export.setRecipelFormId(getInteger(row, "recipelFormId"));
            export.setCreateAt(getString(row, "createAt"));
            export.setUpdateAt(getString(row, "updateAt"));

            exportList.add(export);
        }

        return exportList;
    }

    /**
     * 使用 EasyExcel 导出数据（小数据量专用）
     */
    private void exportWithEasyExcel(List<VendorRawBillExport> dataList, String filePath) {
        // 使用 EasyExcel 写入
        EasyExcel.write(filePath, VendorRawBillExport.class)
                .sheet("供应商账单数据")
                .doWrite(dataList);

        log.info("[VendorExportTools] EasyExcel 导出完成: {}", filePath);
    }

    // ==================== 类型转换辅助方法 ====================

    private String getString(Map<String, Object> row, String key) {
        Object value = row.get(key);
        return value != null ? value.toString() : null;
    }

    private Long getLong(Map<String, Object> row, String key) {
        Object value = row.get(key);
        if (value == null) return null;
        if (value instanceof Long) return (Long) value;
        if (value instanceof Number) return ((Number) value).longValue();
        try {
            return Long.parseLong(value.toString());
        } catch (Exception e) {
            return null;
        }
    }

    private Integer getInteger(Map<String, Object> row, String key) {
        Object value = row.get(key);
        if (value == null) return null;
        if (value instanceof Integer) return (Integer) value;
        if (value instanceof Number) return ((Number) value).intValue();
        try {
            return Integer.parseInt(value.toString());
        } catch (Exception e) {
            return null;
        }
    }

    private java.math.BigDecimal getBigDecimal(Map<String, Object> row, String key) {
        Object value = row.get(key);
        if (value == null) return null;
        if (value instanceof java.math.BigDecimal) return (java.math.BigDecimal) value;
        if (value instanceof Number) return java.math.BigDecimal.valueOf(((Number) value).doubleValue());
        try {
            return new java.math.BigDecimal(value.toString());
        } catch (Exception e) {
            return null;
        }
    }
}
