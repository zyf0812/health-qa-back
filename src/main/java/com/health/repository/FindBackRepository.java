package com.health.repository;

import com.health.domain.User;
import org.springframework.data.jdbc.repository.query.Modifying;
import org.springframework.data.jdbc.repository.query.Query;
import org.springframework.data.repository.CrudRepository;
import org.springframework.stereotype.Repository;

@Repository
public interface FindBackRepository extends CrudRepository<User, Integer> {

    @Query("SELECT EXISTS (SELECT 1 FROM `user` WHERE user_name = :userName AND phone = :phone AND character_id = :characterId)")
    boolean checkUser(String userName, String phone, String characterId);

    @Modifying
    @Query("UPDATE `user` SET password = :password WHERE user_name = :userName")
    void updatePassword(String userName, String password);
}
