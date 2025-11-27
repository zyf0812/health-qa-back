package com.health.controller;

import com.health.common.Result;
import com.health.service.RegisterService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/register")
public class RegisterController {

    @Autowired
    private RegisterService registerService;

    /**
     * 注册接口
     *
     * @param userName 用户名
     * @param password 密码
     * @return 注册结果（true=成功，false=失败）
     */
    @PostMapping("/register")
    public Result<Boolean> register(@RequestParam("userName") String userName, String password, String phone, String characterId) {
        // 调用注册服务,判断注册结果
        if (registerService.register(userName, password, phone, characterId)) {
            return Result.success(true);
        }
        return Result.fail("存储失败，用户已存在");
    }
}
