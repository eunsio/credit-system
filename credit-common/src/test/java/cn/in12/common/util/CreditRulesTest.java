package cn.in12.common.util;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.*;

class CreditRulesTest {

    @Test
    void 合法分值为半步长且不超过上限() {
        assertTrue(CreditRules.isValidScore(new BigDecimal("0.5")));
        assertTrue(CreditRules.isValidScore(new BigDecimal("1.0")));
        assertTrue(CreditRules.isValidScore(new BigDecimal("2.5")));
        assertTrue(CreditRules.isValidScore(new BigDecimal("10.0")));
    }

    @Test
    void 非法分值被拒绝() {
        assertFalse(CreditRules.isValidScore(null));
        assertFalse(CreditRules.isValidScore(BigDecimal.ZERO), "0 分不合法");
        assertFalse(CreditRules.isValidScore(new BigDecimal("-1")));
        assertFalse(CreditRules.isValidScore(new BigDecimal("10.5")), "超过上限");
        assertFalse(CreditRules.isValidScore(new BigDecimal("1.3")), "非 0.5 步长");
        assertFalse(CreditRules.isValidScore(new BigDecimal("2.25")), "非 0.5 步长");
    }

    @Test
    void 建议分值按奖项级别估算() {
        assertEquals(new BigDecimal("4.0"), CreditRules.suggestScore("全国大学生数学建模竞赛一等奖"));
        assertEquals(new BigDecimal("2.0"), CreditRules.suggestScore("省级程序设计竞赛二等奖"));
        assertEquals(new BigDecimal("1.0"), CreditRules.suggestScore("校级创新创业大赛"));
        assertEquals(CreditRules.DEFAULT_SCORE, CreditRules.suggestScore("院级活动"));
        assertEquals(CreditRules.DEFAULT_SCORE, CreditRules.suggestScore(null));
    }

    @Test
    void 建议分值始终合法() {
        for (String title : new String[]{"国家级特等奖", "省级一等奖", "校级三等奖", "其他", ""}) {
            assertTrue(CreditRules.isValidScore(CreditRules.suggestScore(title)), "标题: " + title);
        }
    }
}
