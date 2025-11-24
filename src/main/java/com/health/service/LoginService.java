package com.health.service;

import com.health.repository.LoginRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

@Service
public class LoginService {
    @Autowired
    private LoginRepository loginRepository;

    public Boolean login(String username, String password) {
        return loginRepository.checkLogin(username, password) == 1;
    }
}
