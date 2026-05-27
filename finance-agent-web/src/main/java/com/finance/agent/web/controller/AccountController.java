package com.finance.agent.web.controller;

import com.finance.agent.api.dto.AccountBalanceQuery;
import com.finance.agent.api.vo.AccountBalanceVO;
import com.finance.agent.common.result.Result;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

/**
 * 账簿控制器
 */
@Tag(name = "账簿管理", description = "科目余额、账簿明细查询")
@RestController
@RequestMapping("/api/account")
public class AccountController {
    
    @Operation(summary = "查询科目余额", description = "查询指定期间各科目的余额")
    @PostMapping("/balance")
    public Result<List<AccountBalanceVO>> queryBalance(@RequestBody AccountBalanceQuery query) {
        // TODO: 实现余额查询逻辑
        List<AccountBalanceVO> list = new ArrayList<>();
        
        AccountBalanceVO vo1 = new AccountBalanceVO();
        vo1.setAccountCode("1002");
        vo1.setAccountName("银行存款");
        vo1.setCategory("asset");
        vo1.setLevel(1);
        vo1.setOpeningBalance(new BigDecimal("1000000.00"));
        vo1.setPeriodDebit(new BigDecimal("500000.00"));
        vo1.setPeriodCredit(new BigDecimal("300000.00"));
        vo1.setClosingBalance(new BigDecimal("1200000.00"));
        vo1.setBalanceDirection("debit");
        list.add(vo1);
        
        return Result.success(list);
    }
    
    @Operation(summary = "获取科目树", description = "获取完整的科目树结构")
    @GetMapping("/tree")
    public Result<List<Object>> getAccountTree() {
        // TODO: 实现科目树查询
        return Result.success(new ArrayList<>());
    }
}
