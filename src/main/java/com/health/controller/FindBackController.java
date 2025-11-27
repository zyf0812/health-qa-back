package com.health.controller;

import com.health.common.Result;
import com.health.entity.User;
import com.health.service.FindBackService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 找回密码
 *
 */
@Slf4j
@RestController
@RequestMapping("/api/find")
public class FindBackController {
    @Autowired
    private FindBackService findBackService;

    /**
     * 检查用户信息
     *
     * @param user 用户信息
     * @return 检查结果（true=成功，false=失败）
     */
    @GetMapping
    public Result<Boolean> checkUser(User user) {
        log.info("用户信息：{}", user);
        boolean check = findBackService.checkUser(user);
        if (check) {
            return Result.success(true);
        }
        return Result.fail("用户信息填写错误");
    }

    /**
     * 更新密码
     *
     * @param user 用户信息
     * @return 修改结果
     */
    @PutMapping
    public Result<Boolean> updateInfo(User user) {
        findBackService.updatePassword(user.getUserName(), user.getPassword());
        return Result.success(true);
    }
}
