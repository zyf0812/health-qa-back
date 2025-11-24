package com.health.util;

import java.util.Random;

public class VerificationCode {
    /**
     * 生成一个6位的验证码
     * 验证码由2个随机数字和4个随机字母组成，字符位置随机排列
     * 字母包括大小写字母，大写和小写的概率均为50%
     *
     * @return 返回生成的6位验证码字符串
     */
    public static String generateVerificationCode() {
        // 生成验证码，一共六位，随机两个数字和四个字母，位置随机
        StringBuilder verificationCode = new StringBuilder();
        Random random = new Random();
        int count = 0;
        for (int i = 0; i < 6; i++) {
            if (count < 2) {
                verificationCode.append(random.nextInt(10));
                count++;
            } else {
                // 随机从大小写字母中选择4个，大写小写的概率均为50%
                char ch = (char) ((random.nextBoolean() ? 'A' : 'a') + random.nextInt(26));
                verificationCode.append(ch);
            }
        }
        // 打乱验证码的顺序
        char[] chars = verificationCode.toString().toCharArray();
        for (int i = 0; i < chars.length; i++) {
            int j = random.nextInt(chars.length);
            char temp = chars[i];
            chars[i] = chars[j];
            chars[j] = temp;
        }
        return new String(chars);
    }

}
