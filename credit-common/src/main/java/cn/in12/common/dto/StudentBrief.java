package cn.in12.common.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

/**
 * 学生简要信息（服务间内部调用传输对象，不含密码等敏感字段）。
 */
@Data
@Schema(description = "学生简要信息")
public class StudentBrief {

    @Schema(description = "学生ID")
    private Long id;

    @Schema(description = "学号/用户名")
    private String username;

    @Schema(description = "昵称/姓名")
    private String nickname;

    @Schema(description = "手机号")
    private String phone;

    @Schema(description = "头像")
    private String avatar;
}
