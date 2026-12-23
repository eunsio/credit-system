package cn.in12.apply.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.math.BigDecimal;

/**
 * 按学生聚合的已批准学分（仅来自 sys_credit_apply 本库表，不跨库关联用户表）。
 */
@Data
@Schema(description = "学生学分聚合项")
public class UserCreditAggregate {

    @Schema(description = "学生ID")
    private Long userId;

    @Schema(description = "获奖次数（已批准）")
    private Long awardCount;

    @Schema(description = "已批准学分总和")
    private BigDecimal totalCredits;
}
