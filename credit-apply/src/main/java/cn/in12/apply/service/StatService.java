package cn.in12.apply.service;

import cn.in12.apply.vo.DashboardVO;
import cn.in12.apply.vo.StudentCreditItem;

import java.util.List;

public interface StatService {

    DashboardVO getDashboard();

    /** 全部学生在指定学年（为空表示全部学年）的已批准学分汇总。 */
    List<StudentCreditItem> studentCredits(String academicYear);
}
