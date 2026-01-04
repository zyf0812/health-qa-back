package com.health.service;

import com.health.domain.User;
import com.health.repository.RegisterRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

@Service
public class RegisterService {
    @Autowired
    private RegisterRepository registerRepository;

    public Boolean register(String userName, String password, String phone, String characterId) {
        if (registerRepository.existsByUserName(userName)) {
            return false;
        } else {
            registerRepository.save(new User(userName, password, phone, characterId));
            return true;
        }
    }
}
