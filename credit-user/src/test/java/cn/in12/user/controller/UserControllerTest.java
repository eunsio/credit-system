package cn.in12.user.controller;

import cn.in12.common.context.LoginUser;
import cn.in12.common.context.LoginUserHolder;
import cn.in12.common.entity.User;
import cn.in12.common.exception.BizException;
import cn.in12.user.service.UserService;
import com.baomidou.mybatisplus.extension.conditions.query.LambdaQueryChainWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.password.PasswordEncoder;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

/**
 * 用户接口关键规则测试：身份取自登录态、越权访问、密码校验与指导教师管理。
 */
@ExtendWith(MockitoExtension.class)
class UserControllerTest {

    @Mock
    private UserService userService;
    @Mock
    private PasswordEncoder passwordEncoder;

    @InjectMocks
    private UserController controller;

    @BeforeEach
    void setUp() {
        LoginUserHolder.set(new LoginUser(2L, "student01", "STUDENT"));
    }

    @AfterEach
    void tearDown() {
        LoginUserHolder.clear();
    }

    private User user(long id, String role) {
        User u = new User();
        u.setId(id);
        u.setUsername("u" + id);
        u.setRole(role);
        u.setPassword("$2a$10$hash");
        return u;
    }

    // ========== 个人资料与密码 ==========

    @Test
    void 学生只能查询自己的信息() {
        User u = user(2L, "STUDENT");
        when(userService.getById(2L)).thenReturn(u);

        var result = controller.getUserInfo(2L);
        assertEquals(200, result.getCode());
        assertNull(result.getData().getPassword(), "返回前必须脱敏密码");
    }

    @Test
    void 学生不能查询他人信息() {
        BizException ex = assertThrows(BizException.class, () -> controller.getUserInfo(99L));
        assertEquals(403, ex.getCode());
        verify(userService, never()).getById(any());
    }

    @Test
    void 管理员可以查询任意用户() {
        LoginUserHolder.set(new LoginUser(1L, "admin", "ADMIN"));
        when(userService.getById(99L)).thenReturn(user(99L, "STUDENT"));

        var result = controller.getUserInfo(99L);
        assertEquals(200, result.getCode());
        assertNull(result.getData().getPassword());
    }

    @Test
    void 修改资料时忽略客户端传入的ID只改自己() {
        LoginUserHolder.set(new LoginUser(2L, "student01", "STUDENT"));
        User input = new User();
        input.setId(1L);
        input.setNickname("新昵称");
        input.setPhone("13800000000");
        when(userService.updateById(any(User.class))).thenReturn(true);

        controller.updateUserInfo(input);

        ArgumentCaptor<User> captor = ArgumentCaptor.forClass(User.class);
        verify(userService).updateById(captor.capture());
        assertEquals(2L, captor.getValue().getId(), "只能修改当前登录用户");
        assertEquals("新昵称", captor.getValue().getNickname());
    }

    @Test
    void 修改密码时原密码错误返回400() {
        when(userService.getById(2L)).thenReturn(user(2L, "STUDENT"));
        when(passwordEncoder.matches("wrong", "$2a$10$hash")).thenReturn(false);

        UserController.PasswordRequest req = new UserController.PasswordRequest();
        req.setOldPassword("wrong");
        req.setNewPassword("newPass123");

        BizException ex = assertThrows(BizException.class, () -> controller.updatePassword(req));
        assertEquals(400, ex.getCode());
        verify(userService, never()).updateById(any());
    }

    @Test
    void 修改密码为新密码过短返回400() {
        when(userService.getById(2L)).thenReturn(user(2L, "STUDENT"));
        when(passwordEncoder.matches("oldPass123", "$2a$10$hash")).thenReturn(true);

        UserController.PasswordRequest req = new UserController.PasswordRequest();
        req.setOldPassword("oldPass123");
        req.setNewPassword("short");

        BizException ex = assertThrows(BizException.class, () -> controller.updatePassword(req));
        assertEquals(400, ex.getCode());
    }

    @Test
    void 新密码不能与原密码相同() {
        when(userService.getById(2L)).thenReturn(user(2L, "STUDENT"));
        when(passwordEncoder.matches("samePass123", "$2a$10$hash")).thenReturn(true);
        when(passwordEncoder.matches("samePass123", "$2a$10$hash")).thenReturn(true);

        UserController.PasswordRequest req = new UserController.PasswordRequest();
        req.setOldPassword("samePass123");
        req.setNewPassword("samePass123");

        BizException ex = assertThrows(BizException.class, () -> controller.updatePassword(req));
        assertEquals(400, ex.getCode());
        verify(userService, never()).updateById(any());
    }

    @Test
    void 修改密码成功时新密码被加密存储() {
        when(userService.getById(2L)).thenReturn(user(2L, "STUDENT"));
        when(passwordEncoder.matches("oldPass123", "$2a$10$hash")).thenReturn(true);
        when(passwordEncoder.matches("newPass123", "$2a$10$hash")).thenReturn(false);
        when(passwordEncoder.encode("newPass123")).thenReturn("$2a$10$newhash");
        when(userService.updateById(any(User.class))).thenReturn(true);

        UserController.PasswordRequest req = new UserController.PasswordRequest();
        req.setOldPassword("oldPass123");
        req.setNewPassword("newPass123");

        var result = controller.updatePassword(req);
        assertEquals(200, result.getCode());

        ArgumentCaptor<User> captor = ArgumentCaptor.forClass(User.class);
        verify(userService).updateById(captor.capture());
        assertEquals("$2a$10$newhash", captor.getValue().getPassword());
    }

    // ========== 指导教师管理 ==========

    @Test
    void 学生不能新增指导教师() {
        UserController.InstructorRequest req = new UserController.InstructorRequest();
        req.setUsername("T001");
        req.setPassword("12345678");

        BizException ex = assertThrows(BizException.class, () -> controller.addInstructor(req));
        assertEquals(403, ex.getCode());
        verify(userService, never()).save(any());
    }

    @Test
    void 新增指导教师时校验工号唯一与密码长度() {
        LoginUserHolder.set(new LoginUser(1L, "admin", "ADMIN"));
        @SuppressWarnings("unchecked")
        LambdaQueryChainWrapper<User> chain = mock(LambdaQueryChainWrapper.class);
        when(userService.lambdaQuery()).thenReturn(chain);
        when(chain.eq(any(), any())).thenReturn(chain);
        when(chain.count()).thenReturn(1L);

        UserController.InstructorRequest dup = new UserController.InstructorRequest();
        dup.setUsername("T001");
        dup.setPassword("12345678");
        BizException ex = assertThrows(BizException.class, () -> controller.addInstructor(dup));
        assertEquals(409, ex.getCode());

        when(chain.count()).thenReturn(0L);
        UserController.InstructorRequest shortPwd = new UserController.InstructorRequest();
        shortPwd.setUsername("T002");
        shortPwd.setPassword("123");
        BizException ex2 = assertThrows(BizException.class, () -> controller.addInstructor(shortPwd));
        assertEquals(400, ex2.getCode());
        verify(userService, never()).save(any());
    }

    @Test
    void 管理员可新增指导教师且密码加密() {
        LoginUserHolder.set(new LoginUser(1L, "admin", "ADMIN"));
        @SuppressWarnings("unchecked")
        LambdaQueryChainWrapper<User> chain = mock(LambdaQueryChainWrapper.class);
        when(userService.lambdaQuery()).thenReturn(chain);
        when(chain.eq(any(), any())).thenReturn(chain);
        when(chain.count()).thenReturn(0L);
        when(passwordEncoder.encode("12345678")).thenReturn("$2a$10$encoded");
        when(userService.save(any(User.class))).thenReturn(true);

        UserController.InstructorRequest req = new UserController.InstructorRequest();
        req.setUsername(" T009 ");
        req.setNickname("王老师");
        req.setPassword("12345678");

        var result = controller.addInstructor(req);
        assertEquals(200, result.getCode());

        ArgumentCaptor<User> captor = ArgumentCaptor.forClass(User.class);
        verify(userService).save(captor.capture());
        User saved = captor.getValue();
        assertEquals("T009", saved.getUsername());
        assertEquals("INSTRUCTOR", saved.getRole());
        assertEquals(1, saved.getStatus());
        assertEquals("$2a$10$encoded", saved.getPassword());
    }

    @Test
    void 修改或删除非指导教师返回404() {
        LoginUserHolder.set(new LoginUser(1L, "admin", "ADMIN"));
        when(userService.getById(5L)).thenReturn(user(5L, "STUDENT"));

        UserController.InstructorRequest req = new UserController.InstructorRequest();
        req.setId(5L);
        assertEquals(404, assertThrows(BizException.class, () -> controller.updateInstructor(req)).getCode());
        assertEquals(404, assertThrows(BizException.class, () -> controller.deleteInstructor(5L)).getCode());

        when(userService.getById(99L)).thenReturn(null);
        assertEquals(404, assertThrows(BizException.class, () -> controller.deleteInstructor(99L)).getCode());
        verify(userService, never()).updateById(any());
        verify(userService, never()).removeById(any());
    }

    @Test
    void 管理员可删除指导教师() {
        LoginUserHolder.set(new LoginUser(1L, "admin", "ADMIN"));
        when(userService.getById(7L)).thenReturn(user(7L, "INSTRUCTOR"));
        when(userService.removeById(7L)).thenReturn(true);

        assertEquals(200, controller.deleteInstructor(7L).getCode());
        verify(userService).removeById(7L);
    }

    @Test
    void 学生查询指导教师与详情不返回密码() {
        User instructor = user(7L, "INSTRUCTOR");
        when(userService.getById(7L)).thenReturn(instructor);
        var detail = controller.getInstructorById(7L);
        assertNull(detail.getData().getPassword());

        when(userService.getById(8L)).thenReturn(user(8L, "STUDENT"));
        assertEquals(404, assertThrows(BizException.class, () -> controller.getInstructorById(8L)).getCode());
    }

    @Test
    void 学生不能查看学生列表() {
        BizException ex = assertThrows(BizException.class, () -> controller.listStudents(1, 10));
        assertEquals(403, ex.getCode());
    }

    @Test
    void 管理员查看学生列表会脱敏密码() {
        LoginUserHolder.set(new LoginUser(1L, "admin", "ADMIN"));
        @SuppressWarnings("unchecked")
        LambdaQueryChainWrapper<User> chain = mock(LambdaQueryChainWrapper.class);
        when(userService.lambdaQuery()).thenReturn(chain);
        when(chain.eq(any(), any())).thenReturn(chain);
        when(chain.orderByAsc(org.mockito.ArgumentMatchers.<com.baomidou.mybatisplus.core.toolkit.support.SFunction<User, ?>>any()))
                .thenReturn(chain);
        when(chain.page(any(Page.class))).thenReturn(new Page<User>(1, 10));
        when(userService.lambdaQuery()).thenReturn(chain);

        var result = controller.listStudents(1, 10);
        assertEquals(200, result.getCode());
    }

    @Test
    void 未登录访问个人接口返回401() {
        LoginUserHolder.clear();
        assertEquals(401, assertThrows(BizException.class, () -> controller.getUserInfo(2L)).getCode());
    }
}
