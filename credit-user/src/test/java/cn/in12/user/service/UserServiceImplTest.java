package cn.in12.user.service;

import cn.in12.common.dto.StudentBrief;
import cn.in12.common.entity.User;
import cn.in12.user.mapper.UserMapper;
import cn.in12.user.service.impl.UserServiceImpl;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

/**
 * 用户服务实现测试：学生简要信息列表映射与空结果处理。
 */
@ExtendWith(MockitoExtension.class)
class UserServiceImplTest {

    @Mock
    private UserMapper userMapper;

    @InjectMocks
    private UserServiceImpl userService;

    @Test
    void 学生简要信息映射字段且不包含密码() {
        User u = new User();
        u.setId(2L);
        u.setUsername("student01");
        u.setNickname("小尤");
        u.setPassword("$2a$10$secret");
        u.setPhone("13800000002");
        u.setAvatar("/uploads/a.png");
        u.setRole("STUDENT");

        UserServiceImpl spy = spy(userService);
        doReturn(List.of(u)).when(spy).list(any(LambdaQueryWrapper.class));

        List<StudentBrief> result = spy.listStudentsBrief();

        assertEquals(1, result.size());
        StudentBrief b = result.get(0);
        assertEquals(2L, b.getId());
        assertEquals("student01", b.getUsername());
        assertEquals("小尤", b.getNickname());
        assertEquals("13800000002", b.getPhone());
        assertEquals("/uploads/a.png", b.getAvatar());
    }

    @Test
    void 没有学生时返回空列表() {
        UserServiceImpl spy = spy(userService);
        doReturn(List.of()).when(spy).list(any(LambdaQueryWrapper.class));

        assertTrue(spy.listStudentsBrief().isEmpty());
    }
}
