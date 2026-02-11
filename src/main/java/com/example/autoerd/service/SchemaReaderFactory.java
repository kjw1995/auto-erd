package com.example.autoerd.service;

import com.example.autoerd.dto.DatabaseConnectionRequest;
import com.example.autoerd.enums.DatabaseType;
import org.springframework.stereotype.Component;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;

@Component
public class SchemaReaderFactory {

    public Connection createConnection(DatabaseConnectionRequest request) throws SQLException {
        String url = buildJdbcUrl(request);
        return DriverManager.getConnection(url, request.getUsername(), request.getPassword());
    }

    public SchemaReader getSchemaReader(DatabaseType dbType) {
        return new JdbcSchemaReader();
    }

    private String buildJdbcUrl(DatabaseConnectionRequest request) {
        DatabaseType dbType = request.getDbType();
        String host = request.getHost();
        int port = request.getPort();
        String dbName = request.getDatabaseName();

        return switch (dbType) {
            case MYSQL, MARIADB, POSTGRESQL ->
                    dbType.getJdbcUrlPrefix() + host + ":" + port + "/" + dbName;
            case ORACLE ->
                    dbType.getJdbcUrlPrefix() + host + ":" + port + "/" + dbName;
            case MSSQL ->
                    dbType.getJdbcUrlPrefix() + host + ":" + port + ";databaseName=" + dbName + ";trustServerCertificate=true";
        };
    }
}
