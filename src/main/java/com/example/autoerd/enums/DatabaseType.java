package com.example.autoerd.enums;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

@Getter
@RequiredArgsConstructor
public enum DatabaseType {
    MYSQL("com.mysql.cj.jdbc.Driver", "jdbc:mysql://"),
    POSTGRESQL("org.postgresql.Driver", "jdbc:postgresql://"),
    ORACLE("oracle.jdbc.OracleDriver", "jdbc:oracle:thin:@//"),
    MARIADB("org.mariadb.jdbc.Driver", "jdbc:mariadb://"),
    MSSQL("com.microsoft.sqlserver.jdbc.SQLServerDriver", "jdbc:sqlserver://");

    private final String driverClassName;
    private final String jdbcUrlPrefix;
}
