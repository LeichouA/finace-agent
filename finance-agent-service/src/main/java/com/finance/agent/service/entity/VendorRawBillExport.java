package com.finance.agent.service.entity;

import com.alibaba.excel.annotation.ExcelProperty;
import com.alibaba.excel.annotation.write.style.ColumnWidth;
import lombok.Data;

import java.math.BigDecimal;

/**
 * 供应商原始账单导出实体
 */
@Data
public class VendorRawBillExport {

    @ExcelProperty("ID")
    @ColumnWidth(10)
    private Long id;

    @ExcelProperty("订单号")
    @ColumnWidth(25)
    private String orderid;

    @ExcelProperty("类型")
    @ColumnWidth(10)
    private String typeName;

    @ExcelProperty("剂型名称")
    @ColumnWidth(10)
    private String decoctionName;

    @ExcelProperty("账号")
    @ColumnWidth(15)
    private String userName;

    @ExcelProperty("患者")
    @ColumnWidth(10)
    private String patientName;

    @ExcelProperty("支付时间")
    @ColumnWidth(20)
    private String timePay;

    @ExcelProperty("帖数")
    @ColumnWidth(8)
    private Integer amount;

    @ExcelProperty("药材编码")
    @ColumnWidth(15)
    private String code;

    @ExcelProperty("药材名称")
    @ColumnWidth(15)
    private String medicineName;

    @ExcelProperty("数量")
    @ColumnWidth(10)
    private BigDecimal quantity;

    @ExcelProperty("单位")
    @ColumnWidth(6)
    private String unit;

    @ExcelProperty("实际销售单价")
    @ColumnWidth(12)
    private BigDecimal actualSalePrice;

    @ExcelProperty("总销售价")
    @ColumnWidth(12)
    private BigDecimal totalSaleMoney;

    @ExcelProperty("药材金额(成本)")
    @ColumnWidth(14)
    private BigDecimal medicineAmount;

    @ExcelProperty("销售单价")
    @ColumnWidth(10)
    private BigDecimal salePrice;

    @ExcelProperty("供货价")
    @ColumnWidth(10)
    private BigDecimal supplyPrice;

    @ExcelProperty("实时供货价")
    @ColumnWidth(10)
    private BigDecimal priceSupply;

    @ExcelProperty("实时销售价")
    @ColumnWidth(10)
    private BigDecimal price;

    @ExcelProperty("供应商ID")
    @ColumnWidth(10)
    private Integer supplierId;

    @ExcelProperty("供应商缩写")
    @ColumnWidth(15)
    private String supplierName;

    @ExcelProperty("供应商全称")
    @ColumnWidth(25)
    private String supplierCaption;

    @ExcelProperty("供应商类型")
    @ColumnWidth(10)
    private Integer supplierGid;

    @ExcelProperty("自备厂商类型")
    @ColumnWidth(12)
    private Integer selfType;

    @ExcelProperty("药材ID")
    @ColumnWidth(10)
    private Integer medicineId;

    @ExcelProperty("是否贵细药材")
    @ColumnWidth(12)
    private Integer isValuable;

    @ExcelProperty("是否贵细结算")
    @ColumnWidth(12)
    private Integer isValuableSettle;

    @ExcelProperty("收件人")
    @ColumnWidth(10)
    private String receiverName;

    @ExcelProperty("电话")
    @ColumnWidth(15)
    private String receiverPhone;

    @ExcelProperty("省")
    @ColumnWidth(10)
    private String receiverProvinceName;

    @ExcelProperty("市")
    @ColumnWidth(10)
    private String receiverCityName;

    @ExcelProperty("区")
    @ColumnWidth(10)
    private String receiverRegionName;

    @ExcelProperty("详细地址")
    @ColumnWidth(30)
    private String receiverStreetaddr;

    @ExcelProperty("支付状态")
    @ColumnWidth(10)
    private Integer statusPay;

    @ExcelProperty("派单状态")
    @ColumnWidth(10)
    private Integer isShip;

    @ExcelProperty("校验状态")
    @ColumnWidth(10)
    private Integer verifyStatus;

    @ExcelProperty("备注")
    @ColumnWidth(20)
    private String notes;

    @ExcelProperty("标签")
    @ColumnWidth(15)
    private String tags;

    @ExcelProperty("成本账期")
    @ColumnWidth(12)
    private String costPeriod;

    @ExcelProperty("账期日期")
    @ColumnWidth(12)
    private String costDayPeriod;

    @ExcelProperty("剂型ID")
    @ColumnWidth(10)
    private Integer recipelFormId;

    @ExcelProperty("创建时间")
    @ColumnWidth(20)
    private String createAt;

    @ExcelProperty("更新时间")
    @ColumnWidth(20)
    private String updateAt;
}
