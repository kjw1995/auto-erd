package com.example.autoerd.service;

import com.example.autoerd.dto.ColumnInfo;
import com.example.autoerd.dto.RelationshipInfo;
import com.example.autoerd.dto.TableInfo;

import java.sql.Connection;
import java.sql.DatabaseMetaData;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;

public class JdbcSchemaReader implements SchemaReader {

    @Override
    public List<TableInfo> readTables(Connection connection, String schema) {
        List<TableInfo> tables = new ArrayList<>();
        try {
            DatabaseMetaData metaData = connection.getMetaData();
            ResultSet tableRs = metaData.getTables(schema, schema, "%", new String[]{"TABLE"});

            while (tableRs.next()) {
                String tableName = tableRs.getString("TABLE_NAME");
                String comment = tableRs.getString("REMARKS");
                List<ColumnInfo> columns = readColumns(metaData, schema, tableName);

                tables.add(TableInfo.builder()
                        .tableName(tableName)
                        .comment(comment)
                        .columns(columns)
                        .build());
            }
        } catch (SQLException e) {
            throw new RuntimeException("테이블 정보 읽기 실패: " + e.getMessage(), e);
        }
        return tables;
    }

    private List<ColumnInfo> readColumns(DatabaseMetaData metaData, String schema, String tableName) throws SQLException {
        List<ColumnInfo> columns = new ArrayList<>();
        List<String> primaryKeys = getPrimaryKeys(metaData, schema, tableName);

        ResultSet columnRs = metaData.getColumns(schema, schema, tableName, "%");
        while (columnRs.next()) {
            columns.add(ColumnInfo.builder()
                    .columnName(columnRs.getString("COLUMN_NAME"))
                    .dataType(columnRs.getString("TYPE_NAME"))
                    .columnSize(columnRs.getInt("COLUMN_SIZE"))
                    .nullable(columnRs.getInt("NULLABLE") == DatabaseMetaData.columnNullable)
                    .primaryKey(primaryKeys.contains(columnRs.getString("COLUMN_NAME")))
                    .comment(columnRs.getString("REMARKS"))
                    .build());
        }
        return columns;
    }

    private List<String> getPrimaryKeys(DatabaseMetaData metaData, String schema, String tableName) throws SQLException {
        List<String> pks = new ArrayList<>();
        ResultSet pkRs = metaData.getPrimaryKeys(schema, schema, tableName);
        while (pkRs.next()) {
            pks.add(pkRs.getString("COLUMN_NAME"));
        }
        return pks;
    }

    @Override
    public List<RelationshipInfo> readRelationships(Connection connection, String schema) {
        List<RelationshipInfo> relationships = new ArrayList<>();
        try {
            DatabaseMetaData metaData = connection.getMetaData();
            ResultSet tableRs = metaData.getTables(schema, schema, "%", new String[]{"TABLE"});

            while (tableRs.next()) {
                String tableName = tableRs.getString("TABLE_NAME");
                ResultSet fkRs = metaData.getImportedKeys(schema, schema, tableName);

                while (fkRs.next()) {
                    relationships.add(RelationshipInfo.builder()
                            .sourceTable(fkRs.getString("FKTABLE_NAME"))
                            .sourceColumn(fkRs.getString("FKCOLUMN_NAME"))
                            .targetTable(fkRs.getString("PKTABLE_NAME"))
                            .targetColumn(fkRs.getString("PKCOLUMN_NAME"))
                            .relationshipType("MANY_TO_ONE")
                            .build());
                }
            }
        } catch (SQLException e) {
            throw new RuntimeException("관계 정보 읽기 실패: " + e.getMessage(), e);
        }
        return relationships;
    }
}
