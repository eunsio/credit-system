package cn.in12.apply.controller;

import cn.in12.apply.service.StatService;
import cn.in12.apply.vo.DashboardVO;
import cn.in12.apply.vo.StudentCreditItem;
import cn.in12.common.Result;
import cn.in12.common.web.AuthGuard;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@Tag(name = "数据统计图表")
@RestController
@RequestMapping("/apply")
public class StatController {

    @Autowired
    private StatService statService;

    @Operation(summary = "获取仪表盘统计数据（管理员）")
    @GetMapping("/stat/dashboard")
    public Result<DashboardVO> getDashboard() {
        AuthGuard.requireAdmin();
        DashboardVO vo = statService.getDashboard();
        return Result.success(vo);
    }

    @Operation(summary = "获取全部学生学年学分汇总（管理员，替代前端逐人查询）")
    @GetMapping("/stat/students")
    public Result<List<StudentCreditItem>> studentCredits(
            @RequestParam(value = "academicYear", required = false) String academicYear) {
        AuthGuard.requireAdmin();
        return Result.success(statService.studentCredits(academicYear));
    }
}
