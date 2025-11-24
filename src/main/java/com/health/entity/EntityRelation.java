package com.health.entity;

import lombok.Data;
import org.springframework.data.annotation.Id;

@Data
public class EntityRelation {
    @Id
    private Integer id;
    private Integer sourceId;
    private Integer targetId;
    private String relType;
    private String description;
}
