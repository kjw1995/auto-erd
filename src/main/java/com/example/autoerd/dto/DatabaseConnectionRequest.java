package com.example.autoerd.dto;

import com.example.autoerd.enums.DatabaseType;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import lombok.Data;

@Data
public class DatabaseConnectionRequest {

    @NotNull
    private DatabaseType dbType;

    @NotBlank
    private String host;

    @Positive
    private int port;

    @NotBlank
    private String databaseName;

    @NotBlank
    private String username;

    @NotBlank
    private String password;

    private String schema;
}
