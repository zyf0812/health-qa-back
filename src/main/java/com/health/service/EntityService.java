package com.health.service;

import com.health.entity.Entity;
import com.health.entity.PageResult;
import com.health.repository.EntityRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;

@Service
public class EntityService {

    @Autowired
    private EntityRepository entityRepository;

    /**
     * 创建分页对象
     * 参数：
     * pageNum：当前页码，从1开始
     * pageSize：每页记录数
     */
    //列表为空时，查询所有实体并返回
    public PageResult<Entity> getAllEntity(Integer pageNum, Integer pageSize) {
        Pageable pageable = PageRequest.of(pageNum - 1, pageSize);
        Page<Entity> page = entityRepository.findAll(pageable);

        return new PageResult<>(page.getTotalElements(), page.getContent());
    }

    /**
     * 创建分页对象
     * 参数：
     * type：实体类型
     * pageNum：当前页码，从1开始
     * pageSize：每页记录数
     */
    // 从实体仓库中查询指定类型的实体列表
    public PageResult<Entity> getEntity(String type, Integer pageNum, Integer pageSize) {
        // 创建分页对象(参数：当前页码，每页记录数)
        Pageable pageable = PageRequest.of(pageNum - 1, pageSize);
        Page<Entity> page = entityRepository.findByType(type, pageable);

        return new PageResult<>(page.getTotalElements(), page.getContent());
    }
}