package com.health.service;

import com.health.entity.User;
import com.health.repository.LoginRepository;
import com.health.util.JwtUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.util.HashMap;
import java.util.Map;

@Service
public class LoginService {
    @Autowired
    private LoginRepository loginRepository;

    public Map<String, Object> login(String username, String password) {
        User user = loginRepository.checkLogin(username, password);
        if (user != null) {
            Map<String, Object> claims = new HashMap<>();
            claims.put("id", user.getId());
            claims.put("username", user.getUserName());
            String jwt = JwtUtils.createJwt(claims);
            return Map.of("token", jwt, "username", user.getUserName(), "id", user.getId());
        }
        return null;
    }
}
