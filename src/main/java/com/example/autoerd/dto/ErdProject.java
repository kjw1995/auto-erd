package com.example.autoerd.dto;

import lombok.Builder;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@Builder
public class ErdProject {
    private String id;
    private String name;
    private String sourceType; // DB, FILE, SQL
    private LocalDateTime createdAt;
    private ErdResult erdResult;
    private boolean compact;
}
