package cn.in12.user.controller;

import cn.in12.common.Result;
import cn.in12.common.context.LoginUser;
import cn.in12.common.entity.User;
import cn.in12.common.exception.BizException;
import cn.in12.common.web.AuthGuard;
import cn.in12.user.service.UserService;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;
import lombok.RequiredArgsConstructor;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.web.bind.annotation.*;

@Tag(name = "用户管理模块")
@RestController
@RequestMapping("/user")
@RequiredArgsConstructor
public class UserController {

    private final UserService userService;
    private final PasswordEncoder passwordEncoder;

    @Operation(summary = "根据ID查询用户信息")
    @GetMapping("/{id}")
    public Result<User> getUserInfo(@PathVariable("id") Long id) {
        AuthGuard.requireSelfOrAdmin(id);
        User user = userService.getById(id);
        if (user == null) {
            throw BizException.notFound("用户不存在");
        }
        user.setPassword(null);
        return Result.success(user);
    }

    @Operation(summary = "修改个人基本信息")
    @PutMapping("/update")
    public Result<String> updateUserInfo(@RequestBody User user) {
        LoginUser current = AuthGuard.requireLogin();
        // 忽略客户端传入的 id，只允许修改自己的资料
        User updateData = new User();
        updateData.setId(current.userId());
        updateData.setNickname(user.getNickname());
        updateData.setAvatar(user.getAvatar());
        updateData.setPhone(user.getPhone());
        updateData.setBio(user.getBio());
        updateData.setContactInfo(user.getContactInfo());

        boolean success = userService.updateById(updateData);
        return success ? Result.success("修改成功") : Result.error("修改失败");
    }

    @Operation(summary = "修改当前用户密码")
    @PutMapping("/password")
    public Result<String> updatePassword(@Valid @RequestBody PasswordRequest body) {
        LoginUser current = AuthGuard.requireLogin();
        User user = userService.getById(current.userId());
        if (user == null) {
            throw BizException.notFound("用户不存在");
        }
        if (!passwordEncoder.matches(body.getOldPassword(), user.getPassword())) {
            throw new BizException(400, "原密码错误");
        }
        if (body.getNewPassword().length() < 8) {
            throw new BizException(400, "新密码长度至少为 8 位");
        }
        if (passwordEncoder.matches(body.getNewPassword(), user.getPassword())) {
            throw new BizException(400, "新密码不能与原密码相同");
        }
        User updateData = new User();
        updateData.setId(user.getId());
        updateData.setPassword(passwordEncoder.encode(body.getNewPassword()));
        userService.updateById(updateData);
        return Result.success("密码修改成功");
    }

    // ==================== 指导教师管理 ====================

    @Operation(summary = "查看所有指导教师列表")
    @GetMapping("/instructors")
    public Result<Page<User>> listInstructors(
            @RequestParam(value = "page", defaultValue = "1") int page,
            @RequestParam(value = "size", defaultValue = "10") int size) {
        AuthGuard.requireLogin();
        Page<User> result = userService.lambdaQuery()
                .eq(User::getRole, "INSTRUCTOR")
                .orderByAsc(User::getId)
                .page(new Page<>(page, Math.min(size, 100)));
        result.getRecords().forEach(u -> u.setPassword(null));
        return Result.success(result);
    }

    @Operation(summary = "根据ID查看指导教师详情")
    @GetMapping("/instructor/{id}")
    public Result<User> getInstructorById(@PathVariable("id") Long id) {
        AuthGuard.requireLogin();
        User user = userService.getById(id);
        if (user == null || !"INSTRUCTOR".equals(user.getRole())) {
            throw BizException.notFound("指导教师不存在");
        }
        user.setPassword(null);
        return Result.success(user);
    }

    @Operation(summary = "新增指导教师")
    @PostMapping("/instructor")
    public Result<String> addInstructor(@Valid @RequestBody InstructorRequest body) {
        AuthGuard.requireAdmin();
        Long exists = userService.lambdaQuery().eq(User::getUsername, body.getUsername()).count();
        if (exists != null && exists > 0) {
            throw BizException.conflict("该工号已存在");
        }
        if (body.getPassword() == null || body.getPassword().length() < 8) {
            throw new BizException(400, "初始密码长度至少为 8 位");
        }
        User user = new User();
        user.setUsername(body.getUsername().trim());
        user.setNickname(body.getNickname());
        user.setPassword(passwordEncoder.encode(body.getPassword()));
        user.setPhone(body.getPhone());
        user.setBio(body.getBio());
        user.setContactInfo(body.getContactInfo());
        user.setRole("INSTRUCTOR");
        user.setStatus(1);
        boolean success = userService.save(user);
        return success ? Result.success("新增指导教师成功") : Result.error("新增失败");
    }

    @Operation(summary = "修改指导教师信息")
    @PutMapping("/instructor")
    public Result<String> updateInstructor(@Valid @RequestBody InstructorRequest body) {
        AuthGuard.requireAdmin();
        if (body.getId() == null) {
            throw new BizException(400, "ID不能为空");
        }
        User exist = userService.getById(body.getId());
        if (exist == null || !"INSTRUCTOR".equals(exist.getRole())) {
            throw BizException.notFound("指导教师不存在");
        }
        User updateData = new User();
        updateData.setId(body.getId());
        updateData.setUsername(body.getUsername() == null ? null : body.getUsername().trim());
        if (body.getPassword() != null && !body.getPassword().isBlank()) {
            if (body.getPassword().length() < 8) {
                throw new BizException(400, "密码长度至少为 8 位");
            }
            updateData.setPassword(passwordEncoder.encode(body.getPassword()));
        }
        updateData.setNickname(body.getNickname());
        updateData.setPhone(body.getPhone());
        updateData.setBio(body.getBio());
        updateData.setContactInfo(body.getContactInfo());
        boolean success = userService.updateById(updateData);
        return success ? Result.success("修改成功") : Result.error("修改失败");
    }

    @Operation(summary = "删除指导教师")
    @DeleteMapping("/instructor/{id}")
    public Result<String> deleteInstructor(@PathVariable("id") Long id) {
        AuthGuard.requireAdmin();
        User user = userService.getById(id);
        if (user == null || !"INSTRUCTOR".equals(user.getRole())) {
            throw BizException.notFound("指导教师不存在");
        }
        boolean success = userService.removeById(id);
        return success ? Result.success("删除成功") : Result.error("删除失败");
    }

    // ==================== 学生数据管理 ====================

    @Operation(summary = "查看所有学生列表")
    @GetMapping("/students")
    public Result<Page<User>> listStudents(
            @RequestParam(value = "page", defaultValue = "1") int page,
            @RequestParam(value = "size", defaultValue = "10") int size) {
        AuthGuard.requireAdmin();
        Page<User> result = userService.lambdaQuery()
                .eq(User::getRole, "STUDENT")
                .orderByAsc(User::getId)
                .page(new Page<>(page, Math.min(size, 100)));
        result.getRecords().forEach(u -> u.setPassword(null));
        return Result.success(result);
    }

    @Data
    public static class PasswordRequest {
        @NotBlank(message = "原密码不能为空")
        private String oldPassword;

        @NotBlank(message = "新密码不能为空")
        @Size(min = 8, max = 100, message = "新密码长度需为 8~100 位")
        private String newPassword;
    }

    @Data
    public static class InstructorRequest {
        private Long id;

        @NotBlank(message = "工号不能为空")
        @Size(max = 50, message = "工号长度不能超过 50")
        private String username;

        @Size(max = 30, message = "姓名长度不能超过 30")
        private String nickname;

        private String password;

        @Size(max = 20, message = "手机号长度不能超过 20")
        private String phone;

        @Size(max = 200, message = "简介长度不能超过 200")
        private String bio;

        @Size(max = 100, message = "联系方式长度不能超过 100")
        private String contactInfo;
    }
}
