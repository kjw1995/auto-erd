package com.example.autoerd.dto;

import lombok.Builder;
import lombok.Data;

import java.util.List;

@Data
@Builder
public class TableInfo {
    private String tableName;
    private String comment;
    private List<ColumnInfo> columns;
}
