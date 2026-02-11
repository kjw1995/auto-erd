package com.example.autoerd.service;

import com.example.autoerd.dto.ColumnInfo;
import com.example.autoerd.dto.DatabaseConnectionRequest;
import com.example.autoerd.dto.ErdResult;
import com.example.autoerd.dto.RelationshipInfo;
import com.example.autoerd.dto.TableInfo;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.sql.Connection;
import java.sql.SQLException;
import java.util.List;

@Service
@RequiredArgsConstructor
public class ErdService {

    private final SchemaReaderFactory schemaReaderFactory;
    private final MermaidErdGenerator mermaidErdGenerator;
    private final SqlDdlParser sqlDdlParser;

    public ErdResult generateErd(DatabaseConnectionRequest request, boolean compact) {
        try (Connection connection = schemaReaderFactory.createConnection(request)) {
            SchemaReader reader = schemaReaderFactory.getSchemaReader(request.getDbType());
            String schema = request.getSchema() != null ? request.getSchema() : request.getDatabaseName();

            List<TableInfo> tables = reader.readTables(connection, schema);
            List<RelationshipInfo> relationships = reader.readRelationships(connection, schema);

            markForeignKeyColumns(tables, relationships);
            String mermaidCode = mermaidErdGenerator.generate(tables, relationships, compact);

            return ErdResult.builder()
                    .mermaidCode(mermaidCode)
                    .tables(tables)
                    .relationships(relationships)
                    .build();
        } catch (SQLException e) {
            throw new RuntimeException("데이터베이스 연결 실패: " + e.getMessage(), e);
        }
    }

    public ErdResult generateErdFromFiles(List<MultipartFile> files, boolean compact) {
        StringBuilder allSql = new StringBuilder();
        for (MultipartFile file : files) {
            try {
                allSql.append(new String(file.getBytes(), StandardCharsets.UTF_8));
                allSql.append("\n");
            } catch (IOException e) {
                throw new RuntimeException("파일 읽기 실패: " + file.getOriginalFilename(), e);
            }
        }
        return generateErdFromSql(allSql.toString(), compact);
    }

    public ErdResult generateErdFromSql(String sql, boolean compact) {
        SqlDdlParser.ParseResult result = sqlDdlParser.parse(sql);
        String mermaidCode = mermaidErdGenerator.generate(result.tables(), result.relationships(), compact);

        return ErdResult.builder()
                .mermaidCode(mermaidCode)
                .tables(result.tables())
                .relationships(result.relationships())
                .build();
    }

    private void markForeignKeyColumns(List<TableInfo> tables, List<RelationshipInfo> relationships) {
        for (TableInfo table : tables) {
            for (ColumnInfo column : table.getColumns()) {
                boolean isFk = relationships.stream()
                        .anyMatch(r -> r.getSourceTable().equals(table.getTableName())
                                && r.getSourceColumn().equals(column.getColumnName()));
                column.setForeignKey(isFk);
            }
        }
    }
}
