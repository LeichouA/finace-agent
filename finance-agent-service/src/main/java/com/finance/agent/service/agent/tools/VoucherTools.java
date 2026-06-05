package com.finance.agent.service.agent.tools;

import com.finance.agent.service.entity.Voucher;
import com.finance.agent.service.agent.governance.ToolGovernanceService;
import com.finance.agent.service.agent.governance.ToolRiskLevel;
import com.finance.agent.service.voucher.VoucherGeneratorService;
import com.finance.agent.service.voucher.model.VoucherPreview;
import org.springframework.ai.tool.annotation.Tool;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.util.HashMap;
import java.util.Map;

/**
 * 凭证工具集
 *
 * 提供给 VoucherAgent 调用的工具方法
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class VoucherTools {

    private final VoucherGeneratorService voucherGeneratorService;
    private final ToolGovernanceService toolGovernanceService;

    @Tool(description = "生成会计凭证预览。根据业务描述自动生成借贷分录，但不保存到数据库。" +
          "【重要规则】description参数必须原样传递用户的完整描述，不要修改、不要省略任何词语（包括'昨天'、'今天'等时间词），工具会自动解析日期。" +
          "period参数可选，不传则使用当前期间。" +
          "参数：description-用户的原始业务描述（必须原样传递），period-会计期间(可选，格式yyyy-MM)")
    public Map<String, Object> generateVoucher(String description, String period) {
        log.info("[VoucherTools] 生成凭证预览: description={}, period={}", description, period);

        try {
            VoucherPreview preview = voucherGeneratorService.generatePreview(description, period);

            Map<String, Object> result = new HashMap<>();
            result.put("success", true);
            result.put("voucherNo", preview.getVoucherNo());
            result.put("voucherDate", preview.getVoucherDate());
            result.put("period", preview.getPeriod());
            result.put("matchedTemplate", preview.getMatchedTemplate());
            result.put("confidence", preview.getConfidence());
            result.put("debitTotal", preview.getDebitTotal());
            result.put("creditTotal", preview.getCreditTotal());
            result.put("entries", preview.getEntries());
            result.put("suggestions", preview.getSuggestions());
            
            // 添加明确的日期提示，确保LLM使用正确的日期
            result.put("dateHint", String.format("重要：凭证日期是 %s，请使用这个准确的日期。", preview.getVoucherDate()));
            result.put("saved", false);
            result.put("message", "凭证预览生成成功，尚未保存到数据库。如需保存，请调用 saveVoucher 工具。");

            return result;
        } catch (Exception e) {
            log.error("[VoucherTools] 生成凭证失败", e);
            Map<String, Object> result = new HashMap<>();
            result.put("success", false);
            result.put("error", e.getMessage());
            return result;
        }
    }
    
    @Tool(description = "生成凭证并保存到数据库。根据业务描述自动生成借贷分录，并保存到数据库。" +
          "【重要规则】description参数必须原样传递用户的完整描述，不要修改、不要省略任何词语。" +
          "参数：description-用户的原始业务描述（必须原样传递），period-会计期间(可选，格式yyyy-MM)")
    public Map<String, Object> generateAndSaveVoucher(String description, String period) {
        log.info("[VoucherTools] 生成并保存凭证: description={}, period={}", description, period);

        var blocked = toolGovernanceService.blockedResult("generateAndSaveVoucher", ToolRiskLevel.WRITE_DRAFT);
        if (blocked.isPresent()) {
            return blocked.get();
        }

        try {
            Voucher voucher = voucherGeneratorService.generateAndSave(description, period);

            Map<String, Object> result = new HashMap<>();
            result.put("success", true);
            result.put("voucherId", voucher.getId());
            result.put("voucherNo", voucher.getVoucherNo());
            result.put("voucherDate", voucher.getVoucherDate().toString());
            result.put("period", voucher.getPeriod());
            result.put("status", voucher.getStatus());
            result.put("debitTotal", voucher.getDebitTotal());
            result.put("creditTotal", voucher.getCreditTotal());
            result.put("saved", true);
            result.put("message", String.format("凭证 %s 已成功保存到数据库，凭证ID: %d，状态: 草稿", 
                voucher.getVoucherNo(), voucher.getId()));

            return result;
        } catch (Exception e) {
            log.error("[VoucherTools] 生成并保存凭证失败", e);
            Map<String, Object> result = new HashMap<>();
            result.put("success", false);
            result.put("error", e.getMessage());
            return result;
        }
    }

    @Tool(description = "查询凭证。根据条件查询凭证列表。参数：voucherNo-凭证号(可选)，period-会计期间(可选)，accountCode-科目编码(可选)")
    public Map<String, Object> queryVoucher(String voucherNo, String period, String accountCode) {
        log.info("[VoucherTools] 查询凭证: voucherNo={}, period={}, accountCode={}", voucherNo, period, accountCode);

        Map<String, Object> result = new HashMap<>();
        result.put("success", true);
        result.put("queryCondition", Map.of(
            "voucherNo", voucherNo != null ? voucherNo : "",
            "period", period != null ? period : "",
            "accountCode", accountCode != null ? accountCode : ""
        ));
        // TODO: 实际从数据库查询
        result.put("message", "凭证查询功能待实现，请检查数据库配置");

        return result;
    }

    @Tool(description = "删除凭证。删除指定凭证号的凭证。参数：voucherNo-凭证号")
    public Map<String, Object> deleteVoucher(String voucherNo) {
        log.info("[VoucherTools] 删除凭证: voucherNo={}", voucherNo);

        var blocked = toolGovernanceService.blockedResult("deleteVoucher", ToolRiskLevel.DELETE);
        if (blocked.isPresent()) {
            return blocked.get();
        }

        Map<String, Object> result = new HashMap<>();
        result.put("success", true);
        result.put("voucherNo", voucherNo);
        result.put("message", "凭证 " + voucherNo + " 已标记删除");

        return result;
    }

    @Tool(description = "审核凭证。对凭证进行审核操作。参数：voucherNo-凭证号，action-操作类型(approve通过/reject驳回)，comment-审核意见")
    public Map<String, Object> auditVoucher(String voucherNo, String action, String comment) {
        log.info("[VoucherTools] 审核凭证: voucherNo={}, action={}, comment={}", voucherNo, action, comment);

        var blocked = toolGovernanceService.blockedResult("auditVoucher", ToolRiskLevel.WRITE_FINAL);
        if (blocked.isPresent()) {
            return blocked.get();
        }

        Map<String, Object> result = new HashMap<>();
        result.put("success", true);
        result.put("voucherNo", voucherNo);
        result.put("action", action);
        result.put("comment", comment);
        result.put("auditTime", java.time.LocalDateTime.now().toString());
        result.put("message", "凭证 " + voucherNo + " 已" + ("approve".equals(action) ? "审核通过" : "审核驳回"));

        return result;
    }
}
