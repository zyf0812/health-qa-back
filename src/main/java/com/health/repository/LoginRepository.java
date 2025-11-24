package com.health.repository;

import com.health.entity.User;
import org.springframework.data.jdbc.repository.query.Query;
import org.springframework.data.repository.CrudRepository;
import org.springframework.data.repository.query.Param;

public interface LoginRepository extends CrudRepository<User, Integer> {

    // 登录查询：匹配用户名和密码，返回匹配记录数
    @Query("SELECT COUNT(*) FROM user WHERE user_name = :username AND password = :password")
    Integer checkLogin(@Param("username") String username, @Param("password") String password);
}