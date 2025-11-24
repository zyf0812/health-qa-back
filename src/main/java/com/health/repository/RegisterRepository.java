package com.health.repository;

import com.health.entity.User;
import org.springframework.data.repository.CrudRepository;

public interface RegisterRepository extends CrudRepository<User, Integer> {

    boolean existsByUserName(String userName);
}
