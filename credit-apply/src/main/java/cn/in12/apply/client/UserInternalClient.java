package cn.in12.apply.client;

import cn.in12.common.Result;
import cn.in12.common.dto.StudentBrief;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;

import java.util.List;

/**
 * 调用 credit-user 的内部契约接口，避免统计服务跨库直接查询 sys_user 表。
 */
@FeignClient(name = "credit-user", path = "/user/internal", contextId = "userInternalClient")
public interface UserInternalClient {

    @GetMapping("/students")
    Result<List<StudentBrief>> listStudents();
}
