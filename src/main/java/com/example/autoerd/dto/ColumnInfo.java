package com.example.autoerd.dto;

import lombok.Builder;
import lombok.Data;

@Data
@Builder
public class ColumnInfo {
    private String columnName;
    private String dataType;
    private int columnSize;
    private boolean nullable;
    private boolean primaryKey;
    private boolean foreignKey;
    private String comment;
}
