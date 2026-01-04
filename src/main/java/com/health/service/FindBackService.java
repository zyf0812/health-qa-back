package com.health.service;

import com.health.domain.User;
import com.health.repository.FindBackRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

@Service
public class FindBackService {

    @Autowired
    private FindBackRepository findBackRepository;

    public boolean checkUser(User user) {
        return findBackRepository.checkUser(user.getUserName(), user.getPhone(), user.getCharacterId());
    }

    public void updatePassword(String userName, String password) {
        findBackRepository.updatePassword(userName, password);
    }
}
