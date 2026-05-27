package com.finance.agent.web.controller;

import com.finance.agent.api.dto.VoucherCreateRequest;
import com.finance.agent.api.vo.VoucherVO;
import com.finance.agent.common.result.PageResult;
import com.finance.agent.common.result.Result;
import com.finance.agent.service.voucher.VoucherGeneratorService;
import com.finance.agent.service.voucher.model.VoucherPreview;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

/**
 * 凭证控制器
 */
@Tag(name = "凭证管理", description = "凭证的增删改查和智能生成")
@RestController
@RequestMapping("/api/voucher")
@RequiredArgsConstructor
public class VoucherController {
    
    private final VoucherGeneratorService voucherGeneratorService;
    
    @Operation(summary = "智能生成凭证", description = "根据自然语言描述智能生成凭证预览")
    @PostMapping("/smart-create")
    public Result<VoucherPreview> smartCreate(
            @RequestParam String description,
            @RequestParam(required = false) String period) {
        VoucherPreview preview = voucherGeneratorService.generatePreview(description, period);
        return Result.success(preview);
    }
    
    @Operation(summary = "创建凭证", description = "根据凭证数据创建凭证")
    @PostMapping
    public Result<VoucherVO> create(@RequestBody VoucherCreateRequest request) {
        // TODO: 实现凭证保存逻辑
        VoucherVO vo = new VoucherVO();
        vo.setVoucherNo("记-2024-01-001");
        return Result.success("凭证创建成功", vo);
    }
    
    @Operation(summary = "获取凭证详情", description = "根据ID获取凭证详情")
    @GetMapping("/{id}")
    public Result<VoucherVO> getById(@PathVariable Long id) {
        // TODO: 实现凭证查询逻辑
        return Result.success(new VoucherVO());
    }
    
    @Operation(summary = "分页查询凭证", description = "分页查询凭证列表")
    @GetMapping("/page")
    public Result<PageResult<VoucherVO>> page(
            @RequestParam(defaultValue = "1") Integer current,
            @RequestParam(defaultValue = "10") Integer size,
            @RequestParam(required = false) String period,
            @RequestParam(required = false) String status) {
        // TODO: 实现分页查询逻辑
        return Result.success(new PageResult<>());
    }
    
    @Operation(summary = "过账凭证", description = "将草稿状态的凭证过账")
    @PostMapping("/{id}/post")
    public Result<Void> post(@PathVariable Long id) {
        // TODO: 实现过账逻辑
        return Result.success();
    }
    
    @Operation(summary = "作废凭证", description = "作废指定凭证")
    @PostMapping("/{id}/void")
    public Result<Void> voidVoucher(@PathVariable Long id) {
        // TODO: 实现作废逻辑
        return Result.success();
    }
}
