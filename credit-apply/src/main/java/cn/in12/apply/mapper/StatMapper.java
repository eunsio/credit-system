package cn.in12.apply.mapper;

import cn.in12.apply.vo.GradeStatItem;
import cn.in12.apply.vo.StudentCreditItem;
import cn.in12.apply.vo.TopStudentItem;
import cn.in12.apply.vo.YearItem;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.math.BigDecimal;
import java.util.List;

@Mapper
public interface StatMapper {

    Long countStudents();

    Long countAppliesByStatus(Integer status);

    /** 已批准学分总和：使用 BigDecimal，避免 decimal 被 Long 截断。 */
    BigDecimal totalApprovedCredits();

    List<YearItem> yearStats();

    List<TopStudentItem> topStudents();

    List<GradeStatItem> gradeStats();

    /**
     * 一次性返回全部学生在指定学年的已批准学分汇总（academicYear 为空表示全部学年），
     * 避免前端按学生逐个请求造成的 N+1 查询。
     */
    List<StudentCreditItem> studentCredits(@Param("academicYear") String academicYear);
}
