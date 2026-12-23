package cn.in12.apply.mapper;

import cn.in12.apply.vo.GradeStatItem;
import cn.in12.apply.vo.UserCreditAggregate;
import cn.in12.apply.vo.YearItem;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.math.BigDecimal;
import java.util.List;

/**
 * 统计查询：仅访问 credit-apply 自己的表（sys_credit_apply），
 * 用户维度信息统一通过 {@code UserInternalClient} 向 credit-user 获取，避免跨库 JOIN。
 */
@Mapper
public interface StatMapper {

    /** 出现过申领记录的学生人数（用户服务不可用时的降级口径）。 */
    Long countDistinctApplicants();

    Long countAppliesByStatus(Integer status);

    /** 已批准学分总和：使用 BigDecimal，避免 decimal 被 Long 截断。 */
    BigDecimal totalApprovedCredits();

    List<YearItem> yearStats();

    List<GradeStatItem> gradeStats();

    /**
     * 按学生聚合已批准学分/获奖次数（academicYear 为空表示全部学年），
     * 只查本服务数据表，不关联 sys_user。
     */
    List<UserCreditAggregate> creditByUser(@Param("academicYear") String academicYear);
}
