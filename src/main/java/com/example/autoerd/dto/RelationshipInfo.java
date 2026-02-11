package com.example.autoerd.dto;

import lombok.Builder;
import lombok.Data;

@Data
@Builder
public class RelationshipInfo {
    private String sourceTable;
    private String sourceColumn;
    private String targetTable;
    private String targetColumn;
    private String relationshipType;
}
