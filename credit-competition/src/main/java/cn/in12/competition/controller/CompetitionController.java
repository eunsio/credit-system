package cn.in12.competition.controller;

import cn.in12.common.Result;
import cn.in12.common.exception.BizException;
import cn.in12.common.web.AuthGuard;
import cn.in12.competition.entity.Competition;
import cn.in12.competition.service.CompetitionService;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDateTime;
import java.util.List;

@Tag(name = "比赛信息管理")
@RestController
@RequestMapping("/competition")
public class CompetitionController {

    @Autowired
    private CompetitionService competitionService;

    @Operation(summary = "获取所有比赛信息 (学生/管理员)")
    @GetMapping("/list")
    public Result<Page<Competition>> list(
            @RequestParam(value = "page", defaultValue = "1") int page,
            @RequestParam(value = "size", defaultValue = "10") int size) {
        AuthGuard.requireLogin();
        int safeSize = Math.max(1, Math.min(size, 100));
        int safePage = Math.max(page, 1);
        return Result.success(competitionService.lambdaQuery()
                .orderByDesc(Competition::getStartTime)
                .page(new Page<>(safePage, safeSize)));
    }

    @Operation(summary = "获取当前可参加的比赛 (学生)")
    @GetMapping("/active")
    public Result<List<Competition>> getActiveCompetitions() {
        AuthGuard.requireLogin();
        LocalDateTime now = LocalDateTime.now();
        List<Competition> activeList = competitionService.lambdaQuery()
                .le(Competition::getStartTime, now)
                .ge(Competition::getEndTime, now)
                .list();
        return Result.success(activeList);
    }

    @Operation(summary = "根据ID获取详情")
    @GetMapping("/{id}")
    public Result<Competition> getById(@PathVariable("id") Long id) {
        AuthGuard.requireLogin();
        Competition competition = competitionService.getById(id);
        if (competition == null) {
            throw BizException.notFound("比赛信息不存在");
        }
        return Result.success(competition);
    }

    @Operation(summary = "添加比赛信息 (管理员)")
    @PostMapping("/add")
    public Result<String> add(@RequestBody Competition competition) {
        AuthGuard.requireAdmin();
        validate(competition, true);
        competition.setId(null);
        boolean success = competitionService.save(competition);
        return success ? Result.success("添加成功") : Result.error("添加失败");
    }

    @Operation(summary = "修改比赛信息 (管理员)")
    @PutMapping("/update")
    public Result<String> update(@RequestBody Competition competition) {
        AuthGuard.requireAdmin();
        if (competition.getId() == null) {
            throw new BizException(400, "比赛ID不能为空");
        }
        Competition exist = competitionService.getById(competition.getId());
        if (exist == null) {
            throw BizException.notFound("比赛信息不存在");
        }
        validate(competition, false);
        boolean success = competitionService.updateById(competition);
        return success ? Result.success("修改成功") : Result.error("修改失败");
    }

    @Operation(summary = "删除比赛信息 (管理员)")
    @DeleteMapping("/{id}")
    public Result<String> delete(@PathVariable("id") Long id) {
        AuthGuard.requireAdmin();
        Competition exist = competitionService.getById(id);
        if (exist == null) {
            throw BizException.notFound("比赛信息不存在");
        }
        boolean success = competitionService.removeById(id);
        return success ? Result.success("删除成功") : Result.error("删除失败");
    }

    private void validate(Competition c, boolean creating) {
        if (creating && (c.getTitle() == null || c.getTitle().isBlank())) {
            throw new BizException(400, "比赛名称不能为空");
        }
        if (c.getTitle() != null && c.getTitle().length() > 100) {
            throw new BizException(400, "比赛名称最多 100 个字符");
        }
        if (c.getStartTime() != null && c.getEndTime() != null
                && c.getEndTime().isBefore(c.getStartTime())) {
            throw new BizException(400, "截止日期不能早于开始报名时间");
        }
    }
}
