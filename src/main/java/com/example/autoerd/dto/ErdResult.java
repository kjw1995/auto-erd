package com.example.autoerd.dto;

import lombok.Builder;
import lombok.Data;

import java.util.List;

@Data
@Builder
public class ErdResult {
    private String mermaidCode;
    private List<TableInfo> tables;
    private List<RelationshipInfo> relationships;
}
