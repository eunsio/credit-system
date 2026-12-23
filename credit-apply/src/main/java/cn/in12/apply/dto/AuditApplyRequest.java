package cn.in12.apply.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.math.BigDecimal;

/**
 * 管理员审批请求体：审批人身份取自当前登录态，不接受客户端指定 auditorId。
 */
@Data
@Schema(description = "审批学分申领请求")
public class AuditApplyRequest {

    @Schema(description = "申领记录ID")
    @NotNull(message = "申领记录ID不能为空")
    private Long id;

    @Schema(description = "审核结果: 1-已批准, 2-已驳回")
    @NotNull(message = "审核状态不能为空")
    private Integer status;

    @Schema(description = "审批备注/驳回原因")
    @Size(max = 500, message = "审批备注最多 500 个字符")
    private String remark;

    @Schema(description = "核准学分（可选，批准时可修正分值，需符合学分规则）")
    private BigDecimal creditScore;
}
