package com.health.repository;

import com.health.domain.User;
import org.springframework.data.repository.CrudRepository;

public interface RegisterRepository extends CrudRepository<User, Integer> {

    boolean existsByUserName(String userName);
}
