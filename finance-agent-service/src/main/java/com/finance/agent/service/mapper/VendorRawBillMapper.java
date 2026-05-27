package com.finance.agent.service.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.finance.agent.service.entity.VendorRawBill;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

/**
 * 药采供应商对账 Mapper
 */
@Mapper
public interface VendorRawBillMapper extends BaseMapper<VendorRawBill> {

    /**
     * 供应商销售汇总
     */
    @Select("""
        SELECT
            supplier_id as supplierId,
            supplier_name as supplierName,
            caption as caption,
            COUNT(DISTINCT orderid) as orderCount,
            COUNT(*) as itemCount,
            SUM(total_sale_money) as totalSaleAmount,
            SUM(medicine_amount) as totalMedicineAmount,
            SUM(IFNULL(total_sale_money, 0) - IFNULL(medicine_amount, 0)) as totalGrossProfit
        FROM fin_ext_vendor_raw_bill
        WHERE cost_period = #{costPeriod}
          AND verify_status = 1
        GROUP BY supplier_id, supplier_name, caption
        ORDER BY totalSaleAmount DESC
        """)
    List<Map<String, Object>> supplierSummary(@Param("costPeriod") String costPeriod);

    /**
     * 供应商销售趋势
     */
    @Select("""
        SELECT
            cost_period as costPeriod,
            supplier_id as supplierId,
            supplier_name as supplierName,
            SUM(total_sale_money) as totalSaleAmount,
            COUNT(DISTINCT orderid) as orderCount
        FROM fin_ext_vendor_raw_bill
        WHERE supplier_id = #{supplierId}
          AND verify_status = 1
          AND cost_period >= #{startPeriod}
          AND cost_period <= #{endPeriod}
        GROUP BY cost_period, supplier_id, supplier_name
        ORDER BY cost_period
        """)
    List<Map<String, Object>> supplierTrend(
            @Param("supplierId") Integer supplierId,
            @Param("startPeriod") String startPeriod,
            @Param("endPeriod") String endPeriod);

    /**
     * 药材销售排名
     */
    @Select("""
        SELECT
            t as medicineName,
            code as medicineCode,
            COUNT(DISTINCT orderid) as orderCount,
            SUM(q) as totalQuantity,
            SUM(total_sale_money) as totalSaleAmount,
            AVG(op) as avgUnitPrice
        FROM fin_ext_vendor_raw_bill
        WHERE cost_period = #{costPeriod}
          AND verify_status = 1
        GROUP BY t, code
        ORDER BY totalSaleAmount DESC
        LIMIT #{limit}
        """)
    List<Map<String, Object>> medicineRanking(
            @Param("costPeriod") String costPeriod,
            @Param("limit") int limit);

    /**
     * 剂型销售分布
     */
    @Select("""
        SELECT
            CASE recipel_form_id
                WHEN 101 THEN '中药饮片'
                WHEN 102 THEN '浓缩丸'
                WHEN 103 THEN '颗粒剂'
                WHEN 104 THEN '粉剂'
                WHEN 105 THEN '大密丸'
                WHEN 130 THEN '膏方'
                WHEN 118 THEN '中成药'
                ELSE '其他'
            END as formName,
            recipel_form_id as formId,
            COUNT(DISTINCT orderid) as orderCount,
            SUM(total_sale_money) as totalSaleAmount,
            SUM(amount) as totalPostCount
        FROM fin_ext_vendor_raw_bill
        WHERE cost_period = #{costPeriod}
          AND verify_status = 1
        GROUP BY recipel_form_id
        ORDER BY totalSaleAmount DESC
        """)
    List<Map<String, Object>> formDistribution(@Param("costPeriod") String costPeriod);

    /**
     * 成本毛利分析
     */
    @Select("""
        SELECT
            supplier_id as supplierId,
            supplier_name as supplierName,
            MAX(caption) as caption,
            SUM(total_sale_money) as totalSaleAmount,
            SUM(medicine_amount) as totalCostAmount,
            SUM(IFNULL(total_sale_money, 0) - IFNULL(medicine_amount, 0)) as grossProfit,
            CASE
                WHEN SUM(total_sale_money) > 0
                THEN ROUND((SUM(IFNULL(total_sale_money, 0) - IFNULL(medicine_amount, 0))) / SUM(total_sale_money) * 100, 2)
                ELSE 0
            END as grossProfitRate
        FROM fin_ext_vendor_raw_bill
        WHERE cost_period = #{costPeriod}
          AND verify_status = 1
        GROUP BY supplier_id, supplier_name
        ORDER BY grossProfitRate DESC
        """)
    List<Map<String, Object>> grossProfitAnalysis(@Param("costPeriod") String costPeriod);

    /**
     * 药材毛利明细
     */
    @Select("""
        SELECT
            t as medicineName,
            code as medicineCode,
            is_valuable as isValuable,
            SUM(total_sale_money) as totalSaleAmount,
            SUM(medicine_amount) as totalCostAmount,
            SUM(IFNULL(total_sale_money, 0) - IFNULL(medicine_amount, 0)) as grossProfit,
            CASE
                WHEN SUM(total_sale_money) > 0
                THEN ROUND((SUM(IFNULL(total_sale_money, 0) - IFNULL(medicine_amount, 0))) / SUM(total_sale_money) * 100, 2)
                ELSE 0
            END as grossProfitRate
        FROM fin_ext_vendor_raw_bill
        WHERE cost_period = #{costPeriod}
          AND supplier_id = #{supplierId}
          AND verify_status = 1
        GROUP BY t, code, is_valuable
        ORDER BY grossProfit DESC
        """)
    List<Map<String, Object>> medicineGrossProfit(
            @Param("costPeriod") String costPeriod,
            @Param("supplierId") Integer supplierId);

    /**
     * 月度销售总览
     */
    @Select("""
        SELECT
            cost_period as costPeriod,
            COUNT(DISTINCT orderid) as orderCount,
            COUNT(*) as itemCount,
            SUM(total_sale_money) as totalSaleAmount,
            SUM(medicine_amount) as totalCostAmount,
            COUNT(DISTINCT supplier_id) as supplierCount,
            COUNT(DISTINCT t) as medicineCount
        FROM fin_ext_vendor_raw_bill
        WHERE verify_status = 1
          AND cost_period >= #{startPeriod}
          AND cost_period <= #{endPeriod}
        GROUP BY cost_period
        ORDER BY cost_period
        """)
    List<Map<String, Object>> monthlyOverview(
            @Param("startPeriod") String startPeriod,
            @Param("endPeriod") String endPeriod);

    /**
     * 贵细药材分析
     */
    @Select("""
        SELECT
            t as medicineName,
            code as medicineCode,
            SUM(total_sale_money) as totalSaleAmount,
            SUM(medicine_amount) as totalCostAmount,
            COUNT(DISTINCT orderid) as orderCount
        FROM fin_ext_vendor_raw_bill
        WHERE cost_period = #{costPeriod}
          AND is_valuable = 1
          AND verify_status = 1
        GROUP BY t, code
        ORDER BY totalSaleAmount DESC
        """)
    List<Map<String, Object>> valuableMedicineAnalysis(@Param("costPeriod") String costPeriod);

    /**
     * 供应商销售占比（不含子查询，由应用层计算占比）
     */
    @Select("""
        SELECT
            supplier_id as supplierId,
            supplier_name as supplierName,
            MAX(caption) as caption,
            SUM(total_sale_money) as totalSaleAmount
        FROM fin_ext_vendor_raw_bill
        WHERE cost_period = #{costPeriod}
          AND verify_status = 1
        GROUP BY supplier_id, supplier_name
        ORDER BY totalSaleAmount DESC
        """)
    List<Map<String, Object>> supplierSaleAmount(@Param("costPeriod") String costPeriod);

    /**
     * 供应商销售汇总（分页）
     */
    @Select("""
        SELECT
            supplier_id as supplierId,
            supplier_name as supplierName,
            caption as caption,
            COUNT(DISTINCT orderid) as orderCount,
            COUNT(*) as itemCount,
            SUM(total_sale_money) as totalSaleAmount,
            SUM(medicine_amount) as totalMedicineAmount,
            SUM(IFNULL(total_sale_money, 0) - IFNULL(medicine_amount, 0)) as totalGrossProfit
        FROM fin_ext_vendor_raw_bill
        WHERE cost_period = #{costPeriod}
          AND verify_status = 1
        GROUP BY supplier_id, supplier_name, caption
        ORDER BY totalSaleAmount DESC
        LIMIT #{offset}, #{limit}
        """)
    List<Map<String, Object>> supplierSummaryPaged(
            @Param("costPeriod") String costPeriod,
            @Param("offset") int offset,
            @Param("limit") int limit);

    /**
     * 供应商销售汇总总数（用于分页）
     */
    @Select("""
        SELECT COUNT(DISTINCT supplier_id)
        FROM fin_ext_vendor_raw_bill
        WHERE cost_period = #{costPeriod}
          AND verify_status = 1
        """)
    int supplierSummaryCount(@Param("costPeriod") String costPeriod);

    /**
     * 药材销售排名（分页）
     */
    @Select("""
        SELECT
            t as medicineName,
            code as medicineCode,
            COUNT(DISTINCT orderid) as orderCount,
            SUM(q) as totalQuantity,
            SUM(total_sale_money) as totalSaleAmount,
            AVG(op) as avgUnitPrice
        FROM fin_ext_vendor_raw_bill
        WHERE cost_period = #{costPeriod}
          AND verify_status = 1
        GROUP BY t, code
        ORDER BY totalSaleAmount DESC
        LIMIT #{offset}, #{limit}
        """)
    List<Map<String, Object>> medicineRankingPaged(
            @Param("costPeriod") String costPeriod,
            @Param("offset") int offset,
            @Param("limit") int limit);

    /**
     * 毛利异常预警 - 毛利率<5%或>50%的供应商
     */
    @Select("""
        SELECT
            supplier_id as supplierId,
            supplier_name as supplierName,
            MAX(caption) as caption,
            SUM(total_sale_money) as totalSaleAmount,
            SUM(medicine_amount) as totalCostAmount,
            SUM(IFNULL(total_sale_money, 0) - IFNULL(medicine_amount, 0)) as grossProfit,
            ROUND((SUM(IFNULL(total_sale_money, 0) - IFNULL(medicine_amount, 0))) / NULLIF(SUM(total_sale_money), 0) * 100, 2) as grossProfitRate,
            CASE
                WHEN (SUM(IFNULL(total_sale_money, 0) - IFNULL(medicine_amount, 0))) / NULLIF(SUM(total_sale_money), 0) * 100 < 5 THEN 'LOW'
                ELSE 'HIGH'
            END as anomalyType
        FROM fin_ext_vendor_raw_bill
        WHERE cost_period = #{costPeriod}
          AND verify_status = 1
        GROUP BY supplier_id, supplier_name
        HAVING grossProfitRate < 5 OR grossProfitRate > 50
        ORDER BY grossProfitRate
        """)
    List<Map<String, Object>> grossProfitAnomaly(@Param("costPeriod") String costPeriod);

    /**
     * 供应商同比分析 - 与去年同期对比
     */
    @Select("""
        SELECT
            COALESCE(curr.supplier_id, prev.supplier_id) as supplierId,
            COALESCE(curr.supplier_name, prev.supplier_name) as supplierName,
            COALESCE(curr.saleAmount, 0) as currentSaleAmount,
            COALESCE(curr.grossProfit, 0) as currentGrossProfit,
            COALESCE(prev.saleAmount, 0) as previousSaleAmount,
            COALESCE(prev.grossProfit, 0) as previousGrossProfit,
            CASE
                WHEN COALESCE(prev.saleAmount, 0) > 0
                THEN ROUND((COALESCE(curr.saleAmount, 0) - prev.saleAmount) / prev.saleAmount * 100, 2)
                ELSE NULL
            END as yoySaleGrowth,
            CASE
                WHEN COALESCE(prev.grossProfit, 0) > 0
                THEN ROUND((COALESCE(curr.grossProfit, 0) - prev.grossProfit) / prev.grossProfit * 100, 2)
                ELSE NULL
            END as yoyProfitGrowth,
            CASE
                WHEN prev.supplier_id IS NULL THEN 'NEW'
                WHEN curr.supplier_id IS NULL THEN 'LOST'
                WHEN curr.saleAmount > prev.saleAmount * 1.2 THEN 'GROWTH'
                WHEN curr.saleAmount < prev.saleAmount * 0.8 THEN 'DECLINE'
                ELSE 'STABLE'
            END as trendType
        FROM (
            SELECT supplier_id, supplier_name,
                   SUM(total_sale_money) as saleAmount,
                   SUM(IFNULL(total_sale_money, 0) - IFNULL(medicine_amount, 0)) as grossProfit
            FROM fin_ext_vendor_raw_bill
            WHERE cost_period = #{currentPeriod} AND verify_status = 1
            GROUP BY supplier_id, supplier_name
        ) curr
        LEFT JOIN (
            SELECT supplier_id, supplier_name,
                   SUM(total_sale_money) as saleAmount,
                   SUM(IFNULL(total_sale_money, 0) - IFNULL(medicine_amount, 0)) as grossProfit
            FROM fin_ext_vendor_raw_bill
            WHERE cost_period = #{previousPeriod} AND verify_status = 1
            GROUP BY supplier_id, supplier_name
        ) prev ON curr.supplier_id = prev.supplier_id
        ORDER BY currentSaleAmount DESC
        """)
    List<Map<String, Object>> supplierYoYComparison(
            @Param("currentPeriod") String currentPeriod,
            @Param("previousPeriod") String previousPeriod);

    /**
     * 供应商画像汇总 - 单供应商全维度数据
     */
    @Select("""
        SELECT
            supplier_id as supplierId,
            supplier_name as supplierName,
            MAX(caption) as caption,
            MAX(supplier_gid) as supplierType,
            MAX(self_type) as selfType,
            COUNT(DISTINCT cost_period) as periodCount,
            COUNT(DISTINCT orderid) as totalOrders,
            COUNT(DISTINCT t) as medicineCount,
            COUNT(DISTINCT patient_name) as patientCount,
            COUNT(DISTINCT receiver_province_name) as provinceCount,
            COUNT(DISTINCT receiver_city_name) as cityCount,
            SUM(total_sale_money) as totalSaleAmount,
            SUM(medicine_amount) as totalCostAmount,
            SUM(IFNULL(total_sale_money, 0) - IFNULL(medicine_amount, 0)) as totalGrossProfit,
            ROUND(SUM(IFNULL(total_sale_money, 0) - IFNULL(medicine_amount, 0)) / NULLIF(SUM(total_sale_money), 0) * 100, 2) as avgGrossProfitRate,
            SUM(CASE WHEN is_valuable = 1 THEN total_sale_money ELSE 0 END) as valuableSaleAmount,
            SUM(CASE WHEN recipel_form_id = 101 THEN total_sale_money ELSE 0 END) as formTcmAmount,
            SUM(CASE WHEN recipel_form_id = 102 THEN total_sale_money ELSE 0 END) as formPillAmount,
            SUM(CASE WHEN recipel_form_id = 103 THEN total_sale_money ELSE 0 END) as formGranuleAmount
        FROM fin_ext_vendor_raw_bill
        WHERE supplier_id = #{supplierId}
          AND verify_status = 1
          AND cost_period >= #{startPeriod}
          AND cost_period <= #{endPeriod}
        GROUP BY supplier_id, supplier_name
        """)
    Map<String, Object> supplierProfile(
            @Param("supplierId") Integer supplierId,
            @Param("startPeriod") String startPeriod,
            @Param("endPeriod") String endPeriod);

    /**
     * 药材成本波动分析 - 同一药材成本价格变化
     */
    @Select("""
        SELECT
            t as medicineName,
            code as medicineCode,
            cost_period as costPeriod,
            SUM(q) as totalQuantity,
            SUM(medicine_amount) as totalCostAmount,
            ROUND(AVG(medicine_amount / NULLIF(q, 0)), 4) as avgUnitCost,
            ROUND(AVG(price_supply), 4) as avgSupplyPrice
        FROM fin_ext_vendor_raw_bill
        WHERE medicine_id = #{medicineId}
          AND supplier_id = #{supplierId}
          AND verify_status = 1
          AND cost_period >= #{startPeriod}
          AND cost_period <= #{endPeriod}
        GROUP BY t, code, cost_period
        ORDER BY cost_period
        """)
    List<Map<String, Object>> medicineCostTrend(
            @Param("medicineId") Integer medicineId,
            @Param("supplierId") Integer supplierId,
            @Param("startPeriod") String startPeriod,
            @Param("endPeriod") String endPeriod);

    /**
     * 获取最新账期
     */
    @Select("""
        SELECT MAX(cost_period) as latestPeriod
        FROM fin_ext_vendor_raw_bill
        WHERE verify_status = 1
        """)
    String getLatestPeriod();

    /**
     * 获取可用账期列表
     */
    @Select("""
        SELECT DISTINCT cost_period
        FROM fin_ext_vendor_raw_bill
        WHERE verify_status = 1
        ORDER BY cost_period DESC
        LIMIT 12
        """)
    List<String> getAvailablePeriods();

    /**
     * 根据供应商名称或编码搜索供应商ID
     * 支持模糊匹配
     */
    @Select("""
        SELECT DISTINCT 
            supplier_id as supplierId,
            supplier_name as supplierName,
            caption as caption
        FROM fin_ext_vendor_raw_bill
        WHERE verify_status = 1
          AND (supplier_name LIKE CONCAT('%', #{keyword}, '%')
               OR caption LIKE CONCAT('%', #{keyword}, '%')
               OR supplier_id LIKE CONCAT('%', #{keyword}, '%'))
        ORDER BY supplier_name
        LIMIT 10
        """)
    List<Map<String, Object>> searchSupplier(@Param("keyword") String keyword);

    /**
     * 根据供应商名称精确获取供应商ID
     */
    @Select("""
        SELECT DISTINCT 
            supplier_id as supplierId,
            supplier_name as supplierName
        FROM fin_ext_vendor_raw_bill
        WHERE verify_status = 1
          AND (supplier_name = #{supplierName} OR caption = #{supplierName})
        LIMIT 1
        """)
    Map<String, Object> findSupplierByName(@Param("supplierName") String supplierName);

    /**
     * 供应商画像汇总 - 支持按名称查询
     */
    @Select("""
        SELECT
            supplier_id as supplierId,
            supplier_name as supplierName,
            MAX(caption) as caption,
            MAX(supplier_gid) as supplierType,
            MAX(self_type) as selfType,
            COUNT(DISTINCT cost_period) as periodCount,
            COUNT(DISTINCT orderid) as totalOrders,
            COUNT(DISTINCT t) as medicineCount,
            COUNT(DISTINCT patient_name) as patientCount,
            COUNT(DISTINCT receiver_province_name) as provinceCount,
            COUNT(DISTINCT receiver_city_name) as cityCount,
            SUM(total_sale_money) as totalSaleAmount,
            SUM(medicine_amount) as totalCostAmount,
            SUM(IFNULL(total_sale_money, 0) - IFNULL(medicine_amount, 0)) as totalGrossProfit,
            ROUND(SUM(IFNULL(total_sale_money, 0) - IFNULL(medicine_amount, 0)) / NULLIF(SUM(total_sale_money), 0) * 100, 2) as avgGrossProfitRate,
            SUM(CASE WHEN is_valuable = 1 THEN total_sale_money ELSE 0 END) as valuableSaleAmount,
            SUM(CASE WHEN recipel_form_id = 101 THEN total_sale_money ELSE 0 END) as formTcmAmount,
            SUM(CASE WHEN recipel_form_id = 102 THEN total_sale_money ELSE 0 END) as formPillAmount,
            SUM(CASE WHEN recipel_form_id = 103 THEN total_sale_money ELSE 0 END) as formGranuleAmount
        FROM fin_ext_vendor_raw_bill
        WHERE (supplier_id = #{supplierId} OR supplier_name = #{supplierNameOrId})
          AND verify_status = 1
          AND cost_period >= #{startPeriod}
          AND cost_period <= #{endPeriod}
        GROUP BY supplier_id, supplier_name
        """)
    Map<String, Object> supplierProfileByName(
            @Param("supplierId") Integer supplierId,
            @Param("supplierNameOrId") String supplierNameOrId,
            @Param("startPeriod") String startPeriod,
            @Param("endPeriod") String endPeriod);

    /**
     * 按账期日期查询原始账单数据
     */
    @Select("""
        SELECT
            id,
            type_name as typeName,
            decoction_name as decoctionName,
            orderid,
            user_name as userName,
            patient_name as patientName,
            time_pay as timePay,
            amount,
            code,
            t as medicineName,
            q as quantity,
            u as unit,
            op as actualSalePrice,
            total_sale_money as totalSaleMoney,
            n as nationalStandard,
            eq as equivalent,
            storage_id as storageId,
            time_fax as timeFax,
            caption as supplierCaption,
            supplier_name as supplierName,
            is_ship as isShip,
            status_pay as statusPay,
            p as salePrice,
            sp as supplyPrice,
            price_supply as priceSupply,
            price,
            notes,
            redo_flag as redoFlag,
            redo_notes as redoNotes,
            tags,
            timepay_day as timepayDay,
            type_id as typeId,
            is_decoction as isDecoction,
            org_entity_id as orgEntityId,
            aa_id as aaId,
            supplier_id as supplierId,
            supplier_gid as supplierGid,
            self_type as selfType,
            medicine_id as medicineId,
            is_valuable as isValuable,
            is_valuable_settle as isValuableSettle,
            medicine_detail_id as medicineDetailId,
            data_supplier_id as dataSupplierId,
            redo_data_supplier_id as redoDataSupplierId,
            receiver_name as receiverName,
            receiver_phone as receiverPhone,
            receiver_province_name as receiverProvinceName,
            receiver_city_name as receiverCityName,
            receiver_region_name as receiverRegionName,
            receiver_streetaddr as receiverStreetaddr,
            sync_id as syncId,
            dt,
            create_at as createAt,
            update_at as updateAt,
            verify_status as verifyStatus,
            medicine_amount as medicineAmount,
            calculate_time as calculateTime,
            biz_source as bizSource,
            cost_period as costPeriod,
            cost_day_period as costDayPeriod,
            recipel_form_id as recipelFormId
        FROM fin_ext_vendor_raw_bill
        WHERE cost_day_period = #{costDayPeriod}
        ORDER BY id
        LIMIT #{limit}
        """)
    List<Map<String, Object>> queryByCostDayPeriod(
            @Param("costDayPeriod") String costDayPeriod,
            @Param("limit") int limit);

    /**
     * 按账期日期统计数据量
     */
    @Select("""
        SELECT COUNT(*) as total
        FROM fin_ext_vendor_raw_bill
        WHERE cost_day_period = #{costDayPeriod}
        """)
    int countByCostDayPeriod(@Param("costDayPeriod") String costDayPeriod);

    /**
     * 按账期日期分页查询原始账单数据（支持百万级数据导出）
     *
     * @param costDayPeriod 账期日期
     * @param offset        偏移量
     * @param limit         每页数量
     * @return 数据列表
     */
    @Select("""
        SELECT
            id,
            type_name as typeName,
            decoction_name as decoctionName,
            orderid,
            user_name as userName,
            patient_name as patientName,
            time_pay as timePay,
            amount,
            code,
            t as medicineName,
            q as quantity,
            u as unit,
            op as actualSalePrice,
            total_sale_money as totalSaleMoney,
            medicine_amount as medicineAmount,
            sale_price as salePrice,
            supply_price as supplyPrice,
            price_supply as priceSupply,
            price,
            supplier_id as supplierId,
            supplier_name as supplierName,
            caption as supplierCaption,
            supplier_gid as supplierGid,
            self_type as selfType,
            medicine_id as medicineId,
            is_valuable as isValuable,
            is_valuable_settle as isValuableSettle,
            receiver_name as receiverName,
            receiver_phone as receiverPhone,
            receiver_province_name as receiverProvinceName,
            receiver_city_name as receiverCityName,
            receiver_region_name as receiverRegionName,
            receiver_streetaddr as receiverStreetaddr,
            status_pay as statusPay,
            is_ship as isShip,
            verify_status as verifyStatus,
            notes,
            tags,
            cost_period as costPeriod,
            cost_day_period as costDayPeriod,
            recipel_form_id as recipelFormId,
            create_at as createAt,
            update_at as updateAt
        FROM fin_ext_vendor_raw_bill
        WHERE cost_day_period = #{costDayPeriod}
        ORDER BY id
        LIMIT #{offset}, #{limit}
        """)
    List<Map<String, Object>> queryByCostDayPeriodPaged(
            @Param("costDayPeriod") String costDayPeriod,
            @Param("offset") int offset,
            @Param("limit") int limit);

    /**
     * 查询指定账期日期的最小和最大ID（用于分批导出）
     */
    @Select("""
        SELECT MIN(id) as minId, MAX(id) as maxId
        FROM fin_ext_vendor_raw_bill
        WHERE cost_day_period = #{costDayPeriod}
        """)
    Map<String, Object> getIdRangeByCostDayPeriod(@Param("costDayPeriod") String costDayPeriod);

    /**
     * 按ID范围分批查询原始账单数据（高效分批导出）
     *
     * @param costDayPeriod 账期日期
     * @param minId         起始ID（不含）
     * @param maxId         结束ID（含）
     * @param limit         每批数量
     * @return 数据列表
     */
    @Select("""
        SELECT
            id,
            type_name as typeName,
            decoction_name as decoctionName,
            orderid,
            user_name as userName,
            patient_name as patientName,
            time_pay as timePay,
            amount,
            code,
            t as medicineName,
            q as quantity,
            u as unit,
            op as actualSalePrice,
            total_sale_money as totalSaleMoney,
            medicine_amount as medicineAmount,
            sale_price as salePrice,
            supply_price as supplyPrice,
            price_supply as priceSupply,
            price,
            supplier_id as supplierId,
            supplier_name as supplierName,
            caption as supplierCaption,
            supplier_gid as supplierGid,
            self_type as selfType,
            medicine_id as medicineId,
            is_valuable as isValuable,
            is_valuable_settle as isValuableSettle,
            receiver_name as receiverName,
            receiver_phone as receiverPhone,
            receiver_province_name as receiverProvinceName,
            receiver_city_name as receiverCityName,
            receiver_region_name as receiverRegionName,
            receiver_streetaddr as receiverStreetaddr,
            status_pay as statusPay,
            is_ship as isShip,
            verify_status as verifyStatus,
            notes,
            tags,
            cost_period as costPeriod,
            cost_day_period as costDayPeriod,
            recipel_form_id as recipelFormId,
            create_at as createAt,
            update_at as updateAt
        FROM fin_ext_vendor_raw_bill
        WHERE cost_day_period = #{costDayPeriod}
          AND id > #{minId}
          AND id <= #{maxId}
        ORDER BY id
        LIMIT #{limit}
        """)
    List<Map<String, Object>> queryByCostDayPeriodWithIdRange(
            @Param("costDayPeriod") String costDayPeriod,
            @Param("minId") long minId,
            @Param("maxId") long maxId,
            @Param("limit") int limit);

    // ==================== 半月毛利对比分析 ====================

    /**
     * 供应商半月毛利对比分析
     * 对比同一供应商在指定月份上半月(1-15日)和下半月(16日-月底)的毛利变化
     *
     * @param costPeriod 成本账期(格式:2026-02)
     * @return 各供应商半月毛利对比数据
     */
    @Select("""
        SELECT
            supplier_id as supplierId,
            supplier_name as supplierName,
            MAX(caption) as caption,
            -- 上半月数据 (1-15日)
            SUM(CASE WHEN DAY(cost_day_period) <= 15 THEN total_sale_money ELSE 0 END) as firstHalfSaleAmount,
            SUM(CASE WHEN DAY(cost_day_period) <= 15 THEN medicine_amount ELSE 0 END) as firstHalfCostAmount,
            SUM(CASE WHEN DAY(cost_day_period) <= 15 THEN IFNULL(total_sale_money, 0) - IFNULL(medicine_amount, 0) ELSE 0 END) as firstHalfGrossProfit,
            SUM(CASE WHEN DAY(cost_day_period) <= 15 THEN 1 ELSE 0 END) as firstHalfItemCount,
            COUNT(DISTINCT CASE WHEN DAY(cost_day_period) <= 15 THEN orderid END) as firstHalfOrderCount,
            -- 下半月数据 (16日-月底)
            SUM(CASE WHEN DAY(cost_day_period) > 15 THEN total_sale_money ELSE 0 END) as secondHalfSaleAmount,
            SUM(CASE WHEN DAY(cost_day_period) > 15 THEN medicine_amount ELSE 0 END) as secondHalfCostAmount,
            SUM(CASE WHEN DAY(cost_day_period) > 15 THEN IFNULL(total_sale_money, 0) - IFNULL(medicine_amount, 0) ELSE 0 END) as secondHalfGrossProfit,
            SUM(CASE WHEN DAY(cost_day_period) > 15 THEN 1 ELSE 0 END) as secondHalfItemCount,
            COUNT(DISTINCT CASE WHEN DAY(cost_day_period) > 15 THEN orderid END) as secondHalfOrderCount
        FROM fin_ext_vendor_raw_bill
        WHERE cost_period = #{costPeriod}
          AND verify_status = 1
        GROUP BY supplier_id, supplier_name
        HAVING firstHalfSaleAmount > 0 OR secondHalfSaleAmount > 0
        ORDER BY (firstHalfGrossProfit + secondHalfGrossProfit) DESC
        """)
    List<Map<String, Object>> supplierHalfMonthGrossProfit(@Param("costPeriod") String costPeriod);

    /**
     * 指定供应商半月毛利对比分析
     *
     * @param costPeriod 成本账期
     * @param supplierId 供应商ID
     * @return 该供应商半月毛利对比数据
     */
    @Select("""
        SELECT
            supplier_id as supplierId,
            supplier_name as supplierName,
            MAX(caption) as caption,
            -- 上半月数据 (1-15日)
            SUM(CASE WHEN DAY(cost_day_period) <= 15 THEN total_sale_money ELSE 0 END) as firstHalfSaleAmount,
            SUM(CASE WHEN DAY(cost_day_period) <= 15 THEN medicine_amount ELSE 0 END) as firstHalfCostAmount,
            SUM(CASE WHEN DAY(cost_day_period) <= 15 THEN IFNULL(total_sale_money, 0) - IFNULL(medicine_amount, 0) ELSE 0 END) as firstHalfGrossProfit,
            SUM(CASE WHEN DAY(cost_day_period) <= 15 THEN 1 ELSE 0 END) as firstHalfItemCount,
            COUNT(DISTINCT CASE WHEN DAY(cost_day_period) <= 15 THEN orderid END) as firstHalfOrderCount,
            -- 下半月数据 (16日-月底)
            SUM(CASE WHEN DAY(cost_day_period) > 15 THEN total_sale_money ELSE 0 END) as secondHalfSaleAmount,
            SUM(CASE WHEN DAY(cost_day_period) > 15 THEN medicine_amount ELSE 0 END) as secondHalfCostAmount,
            SUM(CASE WHEN DAY(cost_day_period) > 15 THEN IFNULL(total_sale_money, 0) - IFNULL(medicine_amount, 0) ELSE 0 END) as secondHalfGrossProfit,
            SUM(CASE WHEN DAY(cost_day_period) > 15 THEN 1 ELSE 0 END) as secondHalfItemCount,
            COUNT(DISTINCT CASE WHEN DAY(cost_day_period) > 15 THEN orderid END) as secondHalfOrderCount
        FROM fin_ext_vendor_raw_bill
        WHERE cost_period = #{costPeriod}
          AND supplier_id = #{supplierId}
          AND verify_status = 1
        GROUP BY supplier_id, supplier_name
        """)
    Map<String, Object> supplierHalfMonthGrossProfitById(
            @Param("costPeriod") String costPeriod,
            @Param("supplierId") Integer supplierId);

    /**
     * 供应商半月药材毛利明细对比
     * 对比指定供应商各药材在上半月和下半月的毛利变化
     *
     * @param costPeriod 成本账期
     * @param supplierId 供应商ID
     * @return 各药材半月毛利对比数据
     */
    @Select("""
        SELECT
            medicine_id as medicineId,
            t as medicineName,
            code as medicineCode,
            u as unit,
            MAX(is_valuable) as isValuable,
            -- 上半月数据 (1-15日)
            SUM(CASE WHEN DAY(cost_day_period) <= 15 THEN total_sale_money ELSE 0 END) as firstHalfSaleAmount,
            SUM(CASE WHEN DAY(cost_day_period) <= 15 THEN medicine_amount ELSE 0 END) as firstHalfCostAmount,
            SUM(CASE WHEN DAY(cost_day_period) <= 15 THEN IFNULL(total_sale_money, 0) - IFNULL(medicine_amount, 0) ELSE 0 END) as firstHalfGrossProfit,
            SUM(CASE WHEN DAY(cost_day_period) <= 15 THEN q ELSE 0 END) as firstHalfQuantity,
            SUM(CASE WHEN DAY(cost_day_period) <= 15 THEN 1 ELSE 0 END) as firstHalfItemCount,
            -- 下半月数据 (16日-月底)
            SUM(CASE WHEN DAY(cost_day_period) > 15 THEN total_sale_money ELSE 0 END) as secondHalfSaleAmount,
            SUM(CASE WHEN DAY(cost_day_period) > 15 THEN medicine_amount ELSE 0 END) as secondHalfCostAmount,
            SUM(CASE WHEN DAY(cost_day_period) > 15 THEN IFNULL(total_sale_money, 0) - IFNULL(medicine_amount, 0) ELSE 0 END) as secondHalfGrossProfit,
            SUM(CASE WHEN DAY(cost_day_period) > 15 THEN q ELSE 0 END) as secondHalfQuantity,
            SUM(CASE WHEN DAY(cost_day_period) > 15 THEN 1 ELSE 0 END) as secondHalfItemCount
        FROM fin_ext_vendor_raw_bill
        WHERE cost_period = #{costPeriod}
          AND supplier_id = #{supplierId}
          AND verify_status = 1
        GROUP BY medicine_id, t, code, u
        HAVING firstHalfSaleAmount > 0 OR secondHalfSaleAmount > 0
        ORDER BY (firstHalfGrossProfit + secondHalfGrossProfit) DESC
        """)
    List<Map<String, Object>> supplierMedicineHalfMonthGrossProfit(
            @Param("costPeriod") String costPeriod,
            @Param("supplierId") Integer supplierId);

    /**
     * 全量供应商半月毛利汇总统计
     * 用于分析整体半月毛利趋势
     *
     * @param costPeriod 成本账期
     * @return 整体半月汇总数据
     */
    @Select("""
        SELECT
            -- 上半月汇总 (1-15日)
            SUM(CASE WHEN DAY(cost_day_period) <= 15 THEN total_sale_money ELSE 0 END) as firstHalfSaleAmount,
            SUM(CASE WHEN DAY(cost_day_period) <= 15 THEN medicine_amount ELSE 0 END) as firstHalfCostAmount,
            SUM(CASE WHEN DAY(cost_day_period) <= 15 THEN IFNULL(total_sale_money, 0) - IFNULL(medicine_amount, 0) ELSE 0 END) as firstHalfGrossProfit,
            COUNT(DISTINCT CASE WHEN DAY(cost_day_period) <= 15 THEN orderid END) as firstHalfOrderCount,
            COUNT(DISTINCT CASE WHEN DAY(cost_day_period) <= 15 THEN supplier_id END) as firstHalfSupplierCount,
            -- 下半月汇总 (16日-月底)
            SUM(CASE WHEN DAY(cost_day_period) > 15 THEN total_sale_money ELSE 0 END) as secondHalfSaleAmount,
            SUM(CASE WHEN DAY(cost_day_period) > 15 THEN medicine_amount ELSE 0 END) as secondHalfCostAmount,
            SUM(CASE WHEN DAY(cost_day_period) > 15 THEN IFNULL(total_sale_money, 0) - IFNULL(medicine_amount, 0) ELSE 0 END) as secondHalfGrossProfit,
            COUNT(DISTINCT CASE WHEN DAY(cost_day_period) > 15 THEN orderid END) as secondHalfOrderCount,
            COUNT(DISTINCT CASE WHEN DAY(cost_day_period) > 15 THEN supplier_id END) as secondHalfSupplierCount
        FROM fin_ext_vendor_raw_bill
        WHERE cost_period = #{costPeriod}
          AND verify_status = 1
        """)
    Map<String, Object> overallHalfMonthSummary(@Param("costPeriod") String costPeriod);

    /**
     * 毛利变化TOP供应商
     * 找出下半月比上半月毛利变化最大的供应商
     *
     * @param costPeriod 成本账期
     * @param limit      返回数量
     * @return 毛利变化最大的供应商列表
     */
    @Select("""
        SELECT
            supplier_id as supplierId,
            supplier_name as supplierName,
            MAX(caption) as caption,
            -- 上半月数据
            SUM(CASE WHEN DAY(cost_day_period) <= 15 THEN IFNULL(total_sale_money, 0) - IFNULL(medicine_amount, 0) ELSE 0 END) as firstHalfGrossProfit,
            SUM(CASE WHEN DAY(cost_day_period) <= 15 THEN total_sale_money ELSE 0 END) as firstHalfSaleAmount,
            -- 下半月数据
            SUM(CASE WHEN DAY(cost_day_period) > 15 THEN IFNULL(total_sale_money, 0) - IFNULL(medicine_amount, 0) ELSE 0 END) as secondHalfGrossProfit,
            SUM(CASE WHEN DAY(cost_day_period) > 15 THEN total_sale_money ELSE 0 END) as secondHalfSaleAmount,
            -- 毛利变化
            SUM(CASE WHEN DAY(cost_day_period) > 15 THEN IFNULL(total_sale_money, 0) - IFNULL(medicine_amount, 0) ELSE 0 END)
                - SUM(CASE WHEN DAY(cost_day_period) <= 15 THEN IFNULL(total_sale_money, 0) - IFNULL(medicine_amount, 0) ELSE 0 END) as grossProfitChange
        FROM fin_ext_vendor_raw_bill
        WHERE cost_period = #{costPeriod}
          AND verify_status = 1
        GROUP BY supplier_id, supplier_name
        HAVING firstHalfGrossProfit > 0 OR secondHalfGrossProfit > 0
        ORDER BY grossProfitChange DESC
        LIMIT #{limit}
        """)
    List<Map<String, Object>> topGrossProfitChangeSuppliers(
            @Param("costPeriod") String costPeriod,
            @Param("limit") int limit);
}