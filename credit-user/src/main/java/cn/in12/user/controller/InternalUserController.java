package cn.in12.user.controller;

import cn.in12.common.Result;
import cn.in12.common.dto.StudentBrief;
import cn.in12.user.service.UserService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * 服务间内部接口：由其他微服务通过 Feign 调用；网关已拦截外部对 /user/internal/** 的访问。
 */
@Tag(name = "用户内部接口")
@RestController
@RequestMapping("/user/internal")
@RequiredArgsConstructor
public class InternalUserController {

    private final UserService userService;

    @Operation(summary = "查询全部学生简要信息（内部调用）")
    @GetMapping("/students")
    public Result<List<StudentBrief>> listStudents() {
        return Result.success(userService.listStudentsBrief());
    }
}
