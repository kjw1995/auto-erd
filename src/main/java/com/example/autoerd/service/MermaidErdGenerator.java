package com.example.autoerd.service;

import com.example.autoerd.dto.ColumnInfo;
import com.example.autoerd.dto.RelationshipInfo;
import com.example.autoerd.dto.TableInfo;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
public class MermaidErdGenerator {

    public String generate(List<TableInfo> tables, List<RelationshipInfo> relationships, boolean compact) {
        StringBuilder sb = new StringBuilder();
        sb.append("erDiagram\n");

        for (TableInfo table : tables) {
            sb.append("    ").append(sanitize(table.getTableName())).append(" {\n");
            for (ColumnInfo column : table.getColumns()) {
                if (compact && !column.isPrimaryKey() && !column.isForeignKey()) {
                    continue;
                }
                sb.append("        ")
                        .append(sanitize(column.getDataType()))
                        .append(" ")
                        .append(sanitize(column.getColumnName()));

                if (column.isPrimaryKey()) {
                    sb.append(" PK");
                } else if (column.isForeignKey()) {
                    sb.append(" FK");
                }

                if (!compact && column.getComment() != null && !column.getComment().isBlank()) {
                    sb.append(" \"").append(column.getComment()).append("\"");
                }

                sb.append("\n");
            }
            sb.append("    }\n");
        }

        for (RelationshipInfo rel : relationships) {
            sb.append("    ")
                    .append(sanitize(rel.getTargetTable()))
                    .append(" ||--o{ ")
                    .append(sanitize(rel.getSourceTable()))
                    .append(" : \"")
                    .append(sanitize(rel.getSourceColumn()))
                    .append("\"\n");
        }

        return sb.toString();
    }

    private String sanitize(String name) {
        if (name == null) return "UNKNOWN";
        return name.replaceAll("[^a-zA-Z0-9_]", "_");
    }
}
