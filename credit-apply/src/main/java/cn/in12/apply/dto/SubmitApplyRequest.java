package cn.in12.apply.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.math.BigDecimal;

/**
 * 学生提交学分申领的请求体。
 * 注意：userId / status / auditorId 等服务端字段不接受客户端传入。
 */
@Data
@Schema(description = "提交学分申领请求")
public class SubmitApplyRequest {

    @Schema(description = "获奖名称/项目名称")
    @NotBlank(message = "获奖名称不能为空")
    @Size(max = 200, message = "获奖名称最多 200 个字符")
    private String awardTitle;

    @Schema(description = "获奖证明图片地址，多个用逗号分隔")
    @Size(max = 1000, message = "图片地址过长")
    private String imageUrl;

    @Schema(description = "申请学分分值（可选，服务端按规则校验；不传则由规则估算）")
    private BigDecimal creditScore;

    @Schema(description = "所属学年，如 2024-2025（可选，默认按当前日期推算）")
    @Size(max = 20, message = "学年格式过长")
    private String academicYear;
}
