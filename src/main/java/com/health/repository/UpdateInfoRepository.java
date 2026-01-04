package com.health.repository;

import com.health.domain.User;
import org.springframework.data.jdbc.repository.query.Modifying;
import org.springframework.data.jdbc.repository.query.Query;
import org.springframework.data.repository.CrudRepository;
import org.springframework.stereotype.Repository;

@Repository
public interface UpdateInfoRepository extends CrudRepository<User, Integer> {
    // 根据用户信息查询用户是否存在
    @Query("SELECT EXISTS (SELECT 1 FROM `user` WHERE user_name = :userName AND password = :password AND phone = :phone AND character_id = :characterId)")
    Boolean checkUser(String userName, String password, String phone, String characterId);

    // 更新用户信息
    @Modifying
    @Query("UPDATE `user` SET user_name = :userName, password = :password, phone = :phone WHERE user_name = :userName")
    void updateInfo(String userName, String password, String phone);
}
