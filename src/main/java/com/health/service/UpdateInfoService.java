package com.health.service;

import com.health.entity.User;
import com.health.repository.UpdateInfoRepository;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

@Slf4j
@Service
public class UpdateInfoService {

    @Autowired
    private UpdateInfoRepository updateInfoRepository;

    public Boolean checkUser(User user) {
        return updateInfoRepository.checkUser(user.getUserName(), user.getPassword(), user.getPhone(), user.getCharacterId());
    }

    public void updateInfo(User user) {
        updateInfoRepository.updateInfo(user.getUserName(), user.getPassword(), user.getPhone());
    }
}
