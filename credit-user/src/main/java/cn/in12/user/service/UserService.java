package cn.in12.user.service;

import com.baomidou.mybatisplus.extension.service.IService;
import cn.in12.common.dto.StudentBrief;
import cn.in12.common.entity.User;

import java.util.List;

public interface UserService extends IService<User> {

    List<User> listInstructors();

    /** 全部学生的简要信息（不含密码等敏感字段），供其他微服务聚合统计使用。 */
    List<StudentBrief> listStudentsBrief();
}
