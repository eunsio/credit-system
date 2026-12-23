package cn.in12.user.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import cn.in12.common.dto.StudentBrief;
import cn.in12.common.entity.User;
import cn.in12.user.mapper.UserMapper;
import cn.in12.user.service.UserService;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
public class UserServiceImpl extends ServiceImpl<UserMapper, User> implements UserService {

    @Override
    public List<User> listInstructors() {
        LambdaQueryWrapper<User> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(User::getRole, "INSTRUCTOR");
        return list(wrapper);
    }

    @Override
    public List<StudentBrief> listStudentsBrief() {
        LambdaQueryWrapper<User> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(User::getRole, "STUDENT")
                .orderByAsc(User::getId);
        return list(wrapper).stream().map(u -> {
            StudentBrief brief = new StudentBrief();
            brief.setId(u.getId());
            brief.setUsername(u.getUsername());
            brief.setNickname(u.getNickname());
            brief.setPhone(u.getPhone());
            brief.setAvatar(u.getAvatar());
            return brief;
        }).toList();
    }
}
