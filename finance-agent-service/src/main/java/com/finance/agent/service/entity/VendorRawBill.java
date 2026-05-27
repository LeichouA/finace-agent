package com.finance.agent.service.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * 药采供应商对账全量表实体
 */
@Data
@TableName("fin_ext_vendor_raw_bill")
public class VendorRawBill {

    @TableId(type = IdType.AUTO)
    private Long id;

    /**
     * 类型
     */
    private String typeName;

    /**
     * 剂型
     */
    private String decoctionName;

    /**
     * 订单号
     */
    private String orderid;

    /**
     * 账号
     */
    private String userName;

    /**
     * 患者
     */
    private String patientName;

    /**
     * 支付时间
     */
    private String timePay;

    /**
     * 帖数
     */
    private Integer amount;

    /**
     * 供应商药材编码
     */
    private String code;

    /**
     * 药材
     */
    private String t;

    /**
     * 数量
     */
    private BigDecimal q;

    /**
     * 单位
     */
    private String u;

    /**
     * 实际甘草销售单价
     */
    private BigDecimal op;

    /**
     * 总销售价
     */
    private BigDecimal totalSaleMoney;

    /**
     * 国企标
     */
    private Integer n;

    /**
     * 当量
     */
    private BigDecimal eq;

    /**
     * 药库
     */
    private Integer storageId;

    /**
     * 传单时间
     */
    private Long timeFax;

    /**
     * 供应商
     */
    private String caption;

    /**
     * 供应商缩写
     */
    private String supplierName;

    /**
     * 派单状态 0：默认 1：已发货 2：已传真 3：已签收 4：已派单 5：运输中 10：接方 99：系统自动退款
     */
    private Integer isShip;

    /**
     * 支付状态
     */
    private Integer statusPay;

    /**
     * 付款截止时间
     */
    private Long timeDeadline;

    /**
     * 甘草销售单价
     */
    private BigDecimal p;

    /**
     * 传单时供货价
     */
    private BigDecimal sp;

    /**
     * 实时供货价
     */
    private BigDecimal priceSupply;

    /**
     * 实时销售价格
     */
    private BigDecimal price;

    /**
     * 备注
     */
    private String notes;

    /**
     * 是否转单重做：0否，1是
     */
    private Integer redoFlag;

    /**
     * 转单重做备注
     */
    private String redoNotes;

    /**
     * 标签
     */
    private String tags;

    /**
     * 支付日
     */
    private String timepayDay;

    /**
     * 药方类型
     */
    private Integer typeId;

    /**
     * 剂型
     */
    private Integer isDecoction;

    /**
     * 开方机构实体id
     */
    private Integer orgEntityId;

    /**
     * 开方机构实体id
     */
    private Integer aaId;

    /**
     * 供应商id
     */
    private Integer supplierId;

    /**
     * 供应商类型 1:自备厂商 2：煎药厂商
     */
    private Integer supplierGid;

    /**
     * 自备厂商类型（1：分中心 2:点中心 3:支中心）
     */
    private Integer selfType;

    /**
     * 药材id
     */
    private Integer medicineId;

    /**
     * 是否贵细药材 0 普通药材, 1 贵细药材
     */
    private Integer isValuable;

    /**
     * 是否贵细结算 0：否 1：是
     */
    private Integer isValuableSettle;

    /**
     * 贵细药材清单表id
     */
    private Integer medicineDetailId;

    /**
     * 来源：boc_recipel_data_supplier_content id
     */
    private Integer dataSupplierId;

    /**
     * 来源：boc_recipel_redo_data_supplier_content id
     */
    private Integer redoDataSupplierId;

    /**
     * 收件人
     */
    private String receiverName;

    /**
     * 电话
     */
    private String receiverPhone;

    /**
     * 收件地址省ID
     */
    private Integer receiverProvince;

    /**
     * 收件地址省
     */
    private String receiverProvinceName;

    /**
     * 收件地址市ID
     */
    private Integer receiverCity;

    /**
     * 收件地址市
     */
    private String receiverCityName;

    /**
     * 收件地址区ID
     */
    private Integer receiverRegion;

    /**
     * 收件地址区
     */
    private String receiverRegionName;

    /**
     * 收件详细地址
     */
    private String receiverStreetaddr;

    /**
     * 模拟自增id 同步用
     */
    private Long syncId;

    /**
     * 数仓计算日
     */
    private LocalDate dt;

    /**
     * 创建时间
     */
    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createAt;

    /**
     * 更新时间
     */
    @TableField(fill = FieldFill.INSERT_UPDATE)
    private LocalDateTime updateAt;

    /**
     * 校验字段：0：未校验 1：校验成功 2：校验失败
     */
    private Integer verifyStatus;

    /**
     * 药材金额
     */
    private BigDecimal medicineAmount;

    /**
     * 计算时间
     */
    private LocalDateTime calculateTime;

    /**
     * 业务来源 1：云诊 2：云管
     */
    private Integer bizSource;

    /**
     * 成本账期:2026-03
     */
    private String costPeriod;

    /**
     * 账期日期 2026-03-01
     */
    private LocalDate costDayPeriod;

    /**
     * 剂型 101:中药饮片 102:浓缩丸 103:颗粒剂 104:粉剂 105:大密丸 130:膏方 118:中成药
     */
    private Integer recipelFormId;
}
