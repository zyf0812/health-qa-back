package com.health.service;

import com.health.entity.QaPair;
import com.health.repository.QaRepository;
import com.health.util.AiApiClient;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;

@Service
public class QaService {
    @Autowired
    private QaRepository qaRepository;

    @Autowired
    private AiApiClient aiApiClient;
    private static final String NON_HEALTH_PROMPT = "该问题不属于健康咨询范围，请更换问题";

    public List<String> getAnswer(String question) {
        // 1. 优先查询本地知识库（存在则直接返回，不触发后续调用）
        List<String> localAnswers = qaRepository.findAnswerByQuestion(question);
        if (!localAnswers.isEmpty()) {
            return localAnswers;
        }

        // 2. 调用AI获取回答（AiApiClient已处理健康问题校验）
        String aiAnswer = aiApiClient.getAiAnswer(question);
        List<String> result = new ArrayList<>();
        result.add(aiAnswer);

        // 3. 仅当是有效健康回答时，才存入数据库
        if (!NON_HEALTH_PROMPT.equals(aiAnswer)
                && !"当前暂时无法获取健康建议，请稍后再试～ 若问题紧急，建议直接咨询专业医生。".equals(aiAnswer)) {
            saveQaPair(question, aiAnswer);
        }

        return result;
    }

    private void saveQaPair(String question, String answer) {
        QaPair qaPair = new QaPair();
        qaPair.setQuestion(question);
        qaPair.setAnswer(answer);
        qaRepository.save(qaPair);
    }

    public List<String> getRecommendQuestions() {
        return qaRepository.getRecommendQuestions();
    }
}