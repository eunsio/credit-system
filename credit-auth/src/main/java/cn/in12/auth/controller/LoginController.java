package cn.in12.auth.controller;

import cn.in12.auth.service.AuthService;
import cn.in12.common.Result;
import cn.in12.common.context.LoginUser;
import cn.in12.common.entity.User;
import cn.in12.common.web.AuthGuard;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import lombok.Data;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@Tag(name = "认证管理")
@RestController
@RequestMapping("/auth")
@RequiredArgsConstructor
public class LoginController {

    private final AuthService authService;

    @Operation(summary = "登录接口")
    @PostMapping("/login")
    public Result<Map<String, Object>> login(@Valid @RequestBody LoginRequest body) {
        Map<String, Object> data = authService.login(body.getUsername().trim(), body.getPassword());
        return Result.success(data);
    }

    @Operation(summary = "获取当前登录用户信息")
    @GetMapping("/me")
    public Result<User> me() {
        LoginUser current = AuthGuard.requireLogin();
        return Result.success(authService.currentUser(current.userId()));
    }

    @Data
    public static class LoginRequest {
        @NotBlank(message = "用户名不能为空")
        private String username;

        @NotBlank(message = "密码不能为空")
        private String password;
    }
}
