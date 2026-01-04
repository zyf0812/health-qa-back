package com.health.domain;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.springframework.data.annotation.Id;
import org.springframework.data.relational.core.mapping.Column;

@Data
@AllArgsConstructor
@NoArgsConstructor
public class User {
    @Id
    private Integer id;
    @Column("user_name")
    private String userName;
    private String password;
    private String phone;
    @Column("character_id")
    private String characterId;

    public User(String userName, String password, String phone, String characterId) {
        this.userName = userName;  // 赋值给实体字段
        this.password = password;
        this.phone = phone;
        this.characterId = characterId;
    }
}
