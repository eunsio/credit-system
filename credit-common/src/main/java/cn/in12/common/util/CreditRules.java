package cn.in12.common.util;

import java.math.BigDecimal;
import java.util.List;

/**
 * 创新学分认定规则：学分分值由服务端按认定上限校验/计算，不信任客户端提交值。
 */
public final class CreditRules {

    /** 单项申领允许的最高学分 */
    public static final BigDecimal MAX_SCORE = new BigDecimal("10.0");

    /** 默认分值（客户端未提供时使用） */
    public static final BigDecimal DEFAULT_SCORE = new BigDecimal("2.0");

    private static final List<BigDecimal> ALLOWED_STEPS = List.of(
            new BigDecimal("0.5"), new BigDecimal("1.0"), new BigDecimal("1.5"), new BigDecimal("2.0"),
            new BigDecimal("2.5"), new BigDecimal("3.0"), new BigDecimal("3.5"), new BigDecimal("4.0"),
            new BigDecimal("4.5"), new BigDecimal("5.0"), new BigDecimal("6.0"), new BigDecimal("8.0"),
            new BigDecimal("10.0"));

    private CreditRules() {
    }

    /** 校验学分分值是否合法（0.5 步长、0~10 之间） */
    public static boolean isValidScore(BigDecimal score) {
        if (score == null) {
            return false;
        }
        if (score.compareTo(BigDecimal.ZERO) <= 0 || score.compareTo(MAX_SCORE) > 0) {
            return false;
        }
        return score.remainder(new BigDecimal("0.5")).compareTo(BigDecimal.ZERO) == 0;
    }

    /**
     * 根据奖项名称估算建议分值（简化规则，管理员审批时可修正）。
     */
    public static BigDecimal suggestScore(String awardTitle) {
        if (awardTitle == null) {
            return DEFAULT_SCORE;
        }
        String title = awardTitle;
        if (title.contains("国家级") || title.contains("全国")) {
            return new BigDecimal("4.0");
        }
        if (title.contains("省级") || title.contains("省")) {
            return new BigDecimal("2.0");
        }
        if (title.contains("校级") || title.contains("校")) {
            return new BigDecimal("1.0");
        }
        return DEFAULT_SCORE;
    }

    public static List<BigDecimal> allowedSteps() {
        return ALLOWED_STEPS;
    }
}
