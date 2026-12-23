package cn.in12.apply.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.math.BigDecimal;

/**
 * 单个学生某学年的已批准学分汇总（用于学生数据列表，替代前端 N+1 查询）。
 */
@Data
@Schema(description = "学生学年学分汇总项")
public class StudentCreditItem {

    @Schema(description = "学生ID")
    private Long userId;

    @Schema(description = "学生昵称/姓名")
    private String nickname;

    @Schema(description = "学号/用户名")
    private String username;

    @Schema(description = "手机号")
    private String phone;

    @Schema(description = "头像")
    private String avatar;

    @Schema(description = "获奖次数（已批准）")
    private Long awardCount;

    @Schema(description = "已批准学分总和")
    private BigDecimal totalCredits;
}
