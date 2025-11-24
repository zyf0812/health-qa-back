package com.health.repository;

import com.health.entity.QaPair;
import org.springframework.data.jdbc.repository.query.Query;
import org.springframework.data.repository.CrudRepository;
import org.springframework.data.repository.query.Param;

import java.util.List;

// 必须是接口 + 继承 CrudRepository + 正确的 SQL
public interface QaRepository extends CrudRepository<QaPair, Integer> {
    @Query("SELECT answer FROM qa_pair WHERE question LIKE CONCAT('%', :question, '%')")
    List<String> findAnswerByQuestion(@Param("question") String question);

    //随机数据库中的三个问题
    @Query("SELECT question FROM qa_pair ORDER BY RAND() LIMIT 3")
    List<String> getRecommendQuestions();
}