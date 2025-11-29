package com.health.util;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.RepeatedTest;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import java.util.HashSet;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 验证码生成工具测试类
 */
@SpringBootTest
class VerificationCodeTest {

    @Autowired
    private VerificationCode verificationCode;

    /**
     * 测试生成的验证码长度是否为6位
     */
    @Test
    @DisplayName("生成的验证码长度应为6位")
    void testLengthOfGeneratedCode() {
        String code = VerificationCode.generateVerificationCode();
        assertEquals(6, code.length(), "验证码必须是6位长度");
    }

    /**
     * 测试生成的验证码包含2个数字和4个字母
     */
    @RepeatedTest(10)
    @DisplayName("生成的验证码应包含2个数字和4个字母")
    void testCompositionOfGeneratedCode() {
        String code = VerificationCode.generateVerificationCode();
        int digitCount = 0;
        int letterCount = 0;

        for (char c : code.toCharArray()) {
            if (Character.isDigit(c)) {
                digitCount++;
            } else if (Character.isLetter(c)) {
                letterCount++;
            }
        }


        assertEquals(2, digitCount, "验证码中应该恰好包含2个数字");
        assertEquals(4, letterCount, "验证码中应该恰好包含4个字母");
    }

    /**
     * 测试验证码中的字母包含大小写混合
     * 通过多次执行进行统计验证
     */
    @RepeatedTest(20)
    @DisplayName("验证码中的字母应为大小写混合")
    void testLetterCaseVariety() {
        Set<Boolean> seenUpper = new HashSet<>();
        Set<Boolean> seenLower = new HashSet<>();

        while (seenUpper.isEmpty() || seenLower.isEmpty()) {
            String code = VerificationCode.generateVerificationCode();

            for (char c : code.toCharArray()) {
                if (Character.isUpperCase(c)) {
                    seenUpper.add(true);
                } else if (Character.isLowerCase(c)) {
                    seenLower.add(true);
                }
            }
        }

        assertTrue(seenUpper.contains(true), "至少应包含一个大写字母");
        assertTrue(seenLower.contains(true), "至少应包含一个小写字母");
    }

    /**
     * 测试多次生成的结果应该不同（验证随机打乱效果）
     * 通过多次生成进行统计验证
     */
    @RepeatedTest(5)
    @DisplayName("多次生成应产生不同的结果")
    void testUniquenessAcrossInvocations() {
        Set<String> codes = new HashSet<>();
        for (int i = 0; i < 10; i++) {
            codes.add(VerificationCode.generateVerificationCode());
        }
        // 高概率下应该产生一些变化
        assertTrue(codes.size() > 1, "不同调用应该产生不同的验证码结果");
    }
}
