package com.health.controller;

import com.health.common.Result;
import com.health.service.LoginService;
import com.health.util.VerificationCode;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;


@RestController
@RequestMapping("/api/log")
public class LoginController {

    @Autowired
    private LoginService loginService;
    private String vCode; // 存储当前验证码（注意：单机版适用，集群需用缓存）

    /**
     * 获取文本验证码
     *
     * @return 验证码字符串
     */
    @GetMapping("/vcode")
    public Result<String> getVCode() {
        vCode = VerificationCode.generateVerificationCode();
        return Result.success(vCode);
    }

    /**
     * 登录接口（GET方式，适配前端参数传递）
     *
     * @param username 用户名
     * @param password 密码
     * @param code     验证码（前端传递的参数名）
     * @return 登录结果（true=成功，false=失败）
     */
    @GetMapping("/login")
    public Result<Boolean> login(String username, String password, String code) {
        // 1. 校验验证码是否为空
        if (code == null || code.trim().isEmpty()) {
            return Result.fail("请输入验证码");
        }

        // 2. 校验验证码是否正确
        if (!code.equals(vCode)) {
            vCode = VerificationCode.generateVerificationCode(); // 错误后刷新验证码
            return Result.fail("验证码错误");
        }

        // 3. 校验用户名和密码（委托给LoginService处理）
        boolean loginSuccess = loginService.login(username, password);
        if (loginSuccess) {
            return Result.success(true);
        }
        return Result.fail("用户名或密码错误");
    }
}