package com.finance.agent.service.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * 会计科目实体
 */
@Data
@TableName("fa_account")
public class Account {
    
    @TableId(type = IdType.AUTO)
    private Long id;
    
    /**
     * 科目编码
     */
    private String code;
    
    /**
     * 科目名称
     */
    private String name;
    
    /**
     * 父科目ID
     */
    private Long parentId;
    
    /**
     * 科目类别：asset-资产, liability-负债, equity-权益, income-收入, expense-费用
     */
    private String category;
    
    /**
     * 科目级别：1-5
     */
    private Integer level;
    
    /**
     * 余额方向：debit-借方, credit-贷方
     */
    private String balanceDirection;
    
    /**
     * 是否末级科目
     */
    private Boolean isLeaf;
    
    /**
     * 是否启用
     */
    private Boolean enabled;
    
    /**
     * 辅助核算类型：customer-客户, supplier-供应商, department-部门, project-项目等
     */
    private String auxiliaryTypes;
    
    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createTime;
    
    @TableField(fill = FieldFill.INSERT_UPDATE)
    private LocalDateTime updateTime;
}
