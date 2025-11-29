package com.health.repository;

import com.health.entity.Entity;
import org.jetbrains.annotations.NotNull;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.repository.PagingAndSortingRepository;
import org.springframework.stereotype.Repository;


@Repository
public interface EntityRepository extends PagingAndSortingRepository<Entity, Long> {

    // 根据type分页查询实体，返回Page对象
    Page<Entity> findByType(String type, Pageable pageable);

    // 查询所有实体（分页）
    @NotNull Page<Entity> findAll(@NotNull Pageable pageable);
}