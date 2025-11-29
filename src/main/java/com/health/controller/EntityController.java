package com.health.controller;

import com.health.common.Result;
import com.health.entity.Entity;
import com.health.entity.PageResult;
import com.health.service.EntityService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class EntityController {
    @Autowired
    private EntityService entityService;

    @GetMapping("/api/entity/list")
    public Result<PageResult<Entity>> typeFindEntity(@RequestParam String type, Integer pageNum, Integer pageSize) {
        // 参数校验（非空判断）
        if (type == null || type.trim().isEmpty()) {
            PageResult<Entity> list = entityService.getAllEntity(pageNum, pageSize);
            return Result.success(list);
        }
        PageResult<Entity> list = entityService.getEntity(type, pageNum, pageSize);
        return Result.success(list);
    }
}
