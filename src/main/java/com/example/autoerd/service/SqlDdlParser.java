package com.example.autoerd.service;

import com.example.autoerd.dto.ColumnInfo;
import com.example.autoerd.dto.RelationshipInfo;
import com.example.autoerd.dto.TableInfo;
import net.sf.jsqlparser.parser.CCJSqlParserUtil;
import net.sf.jsqlparser.statement.Statement;
import net.sf.jsqlparser.statement.alter.Alter;
import net.sf.jsqlparser.statement.alter.AlterExpression;
import net.sf.jsqlparser.statement.create.table.ColDataType;
import net.sf.jsqlparser.statement.create.table.ColumnDefinition;
import net.sf.jsqlparser.statement.create.table.CreateTable;
import net.sf.jsqlparser.statement.create.table.ForeignKeyIndex;
import net.sf.jsqlparser.statement.create.table.Index;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

@Service
public class SqlDdlParser {

    private static final Pattern BLOCK_COMMENT = Pattern.compile("/\\*.*?\\*/", Pattern.DOTALL);
    private static final Pattern LINE_COMMENT = Pattern.compile("--[^\n]*");
    private static final Pattern MYSQL_CONDITIONAL_COMMENT = Pattern.compile("/\\*![0-9]*.*?\\*/", Pattern.DOTALL);

    private static final Pattern CREATE_TABLE_HEAD = Pattern.compile(
            "CREATE\\s+TABLE\\s+(?:IF\\s+NOT\\s+EXISTS\\s+)?(?:`|\"|\\[)?([\\w.]+)(?:`|\"|\\])?\\s*\\(",
            Pattern.CASE_INSENSITIVE
    );
    private static final Pattern FK_PATTERN = Pattern.compile(
            "FOREIGN\\s+KEY\\s*\\(([^)]+)\\)\\s*REFERENCES\\s+(?:`|\"|\\[)?([\\w.]+)(?:`|\"|\\])?\\s*\\(([^)]+)\\)",
            Pattern.CASE_INSENSITIVE
    );
    private static final Pattern PK_PATTERN = Pattern.compile(
            "PRIMARY\\s+KEY\\s*\\(([^)]+)\\)",
            Pattern.CASE_INSENSITIVE
    );
    private static final Pattern COMMENT_VALUE = Pattern.compile(
            "COMMENT\\s+'([^']*)'",
            Pattern.CASE_INSENSITIVE
    );
    private static final Pattern ALTER_FK_PATTERN = Pattern.compile(
            "ALTER\\s+TABLE\\s+(?:`|\"|\\[)?([\\w.]+)(?:`|\"|\\])?\\s+ADD\\s+" +
                    "(?:CONSTRAINT\\s+(?:`|\"|\\[)?[\\w]+(?:`|\"|\\])?\\s+)?" +
                    "FOREIGN\\s+KEY\\s*\\(([^)]+)\\)\\s*REFERENCES\\s+" +
                    "(?:`|\"|\\[)?([\\w.]+)(?:`|\"|\\])?\\s*\\(([^)]+)\\)",
            Pattern.CASE_INSENSITIVE
    );
    private static final Pattern COL_PATTERN = Pattern.compile(
            "^(?:`|\"|\\[)?([\\w]+)(?:`|\"|\\])?\\s+(\\w+)(?:\\(([^)]+)\\))?(.*)?$",
            Pattern.CASE_INSENSITIVE | Pattern.DOTALL
    );

    private static final Set<String> CONSTRAINT_KEYWORDS = Set.of(
            "PRIMARY", "FOREIGN", "UNIQUE", "INDEX", "KEY", "CHECK",
            "CONSTRAINT", "FULLTEXT", "SPATIAL", "USING"
    );

    public ParseResult parse(String sql) {
        List<TableInfo> tables = new ArrayList<>();
        List<RelationshipInfo> relationships = new ArrayList<>();

        String cleaned = removeComments(sql);
        List<String> statements = splitStatements(cleaned);

        for (String rawStmt : statements) {
            String trimmed = rawStmt.trim();
            if (trimmed.isEmpty()) continue;

            // 1차: JSqlParser 시도
            if (tryJsqlParser(trimmed, tables, relationships)) {
                continue;
            }

            // 2차: Regex 폴백
            String upperNorm = trimmed.toUpperCase().replaceAll("\\s+", " ").trim();
            if (upperNorm.startsWith("CREATE TABLE")) {
                parseCreateTableRegex(trimmed, tables, relationships);
            } else if (upperNorm.contains("ALTER TABLE") && upperNorm.contains("FOREIGN KEY")) {
                parseAlterTableFkRegex(trimmed, relationships);
            }
        }

        if (tables.isEmpty()) {
            throw new RuntimeException("파싱 가능한 CREATE TABLE 구문을 찾지 못했습니다. " +
                    "CREATE TABLE 문이 포함된 SQL 파일인지 확인해주세요.");
        }

        markForeignKeyColumns(tables, relationships);
        return new ParseResult(tables, relationships);
    }

    // ========== JSqlParser 기반 파싱 ==========

    private boolean tryJsqlParser(String sql, List<TableInfo> tables, List<RelationshipInfo> relationships) {
        try {
            Statement parsed = CCJSqlParserUtil.parse(sql);
            if (parsed instanceof CreateTable createTable) {
                parseCreateTableJsql(createTable, tables, relationships);
                return true;
            } else if (parsed instanceof Alter alter) {
                parseAlterTableJsql(alter, relationships);
                return true;
            }
        } catch (Exception ignored) {
        }
        return false;
    }

    private void parseCreateTableJsql(CreateTable createTable,
                                      List<TableInfo> tables,
                                      List<RelationshipInfo> relationships) {
        String tableName = cleanName(createTable.getTable().getName());
        Set<String> primaryKeys = new HashSet<>();

        if (createTable.getIndexes() != null) {
            for (Index index : createTable.getIndexes()) {
                if ("PRIMARY KEY".equalsIgnoreCase(index.getType())) {
                    index.getColumnsNames().forEach(n -> primaryKeys.add(cleanName(n)));
                }
            }
        }

        List<ColumnInfo> columns = new ArrayList<>();
        if (createTable.getColumnDefinitions() != null) {
            for (ColumnDefinition colDef : createTable.getColumnDefinitions()) {
                String colName = cleanName(colDef.getColumnName());
                ColDataType colDataType = colDef.getColDataType();
                String dataType = colDataType.getDataType();

                boolean isPk = primaryKeys.contains(colName);
                boolean nullable = true;
                String comment = null;

                if (colDef.getColumnSpecs() != null) {
                    String specs = String.join(" ", colDef.getColumnSpecs()).toUpperCase();
                    if (specs.contains("PRIMARY KEY")) isPk = true;
                    if (specs.contains("NOT NULL")) nullable = false;
                    comment = extractCommentFromSpecs(colDef.getColumnSpecs());
                }

                int columnSize = 0;
                if (colDataType.getArgumentsStringList() != null
                        && !colDataType.getArgumentsStringList().isEmpty()) {
                    try {
                        columnSize = Integer.parseInt(colDataType.getArgumentsStringList().get(0));
                    } catch (NumberFormatException ignored) {
                    }
                }

                columns.add(ColumnInfo.builder()
                        .columnName(colName).dataType(dataType).columnSize(columnSize)
                        .nullable(nullable).primaryKey(isPk).comment(comment)
                        .build());
            }
        }

        tables.add(TableInfo.builder().tableName(tableName).columns(columns).build());

        if (createTable.getIndexes() != null) {
            for (Index index : createTable.getIndexes()) {
                if (index instanceof ForeignKeyIndex fk) {
                    addFkRelationship(tableName, fk.getColumnsNames(),
                            cleanName(fk.getTable().getName()), fk.getReferencedColumnNames(), relationships);
                }
            }
        }
    }

    private void parseAlterTableJsql(Alter alter, List<RelationshipInfo> relationships) {
        String tableName = cleanName(alter.getTable().getName());
        if (alter.getAlterExpressions() == null) return;

        for (AlterExpression expr : alter.getAlterExpressions()) {
            if (expr.getIndex() instanceof ForeignKeyIndex fk) {
                addFkRelationship(tableName, fk.getColumnsNames(),
                        cleanName(fk.getTable().getName()), fk.getReferencedColumnNames(), relationships);
            }
        }
    }

    // ========== Regex 폴백 파싱 ==========

    private void parseCreateTableRegex(String sql, List<TableInfo> tables, List<RelationshipInfo> relationships) {
        Matcher nameMatcher = CREATE_TABLE_HEAD.matcher(sql);
        if (!nameMatcher.find()) return;

        String tableName = cleanName(nameMatcher.group(1));
        String body = extractParenthesizedBody(sql, nameMatcher.end() - 1);
        if (body == null) return;

        List<String> definitions = splitByCommaRespectingParens(body);
        List<ColumnInfo> columns = new ArrayList<>();
        Set<String> primaryKeys = new HashSet<>();

        for (String def : definitions) {
            String trimDef = def.trim();
            if (trimDef.isEmpty()) continue;

            String firstWord = extractFirstWord(trimDef);

            // CONSTRAINT name ... 형태 처리
            if ("CONSTRAINT".equals(firstWord)) {
                Matcher fkM = FK_PATTERN.matcher(trimDef);
                if (fkM.find()) {
                    addFkFromRegex(fkM, tableName, relationships);
                    continue;
                }
                Matcher pkM = PK_PATTERN.matcher(trimDef);
                if (pkM.find()) {
                    addPkFromRegex(pkM, primaryKeys);
                }
                continue;
            }

            // 제약조건 키워드로 시작하는 경우
            if (CONSTRAINT_KEYWORDS.contains(firstWord)) {
                if ("PRIMARY".equals(firstWord)) {
                    Matcher pkM = PK_PATTERN.matcher(trimDef);
                    if (pkM.find()) addPkFromRegex(pkM, primaryKeys);
                } else if ("FOREIGN".equals(firstWord)) {
                    Matcher fkM = FK_PATTERN.matcher(trimDef);
                    if (fkM.find()) addFkFromRegex(fkM, tableName, relationships);
                }
                continue;
            }

            // 컬럼 정의 파싱
            ColumnInfo col = parseColumnRegex(trimDef);
            if (col != null) columns.add(col);
        }

        // PK 마킹
        for (ColumnInfo col : columns) {
            if (primaryKeys.contains(col.getColumnName())) {
                col.setPrimaryKey(true);
            }
        }

        if (!columns.isEmpty()) {
            tables.add(TableInfo.builder().tableName(tableName).columns(columns).build());
        }
    }

    private void parseAlterTableFkRegex(String sql, List<RelationshipInfo> relationships) {
        Matcher m = ALTER_FK_PATTERN.matcher(sql);
        if (m.find()) {
            String tableName = cleanName(m.group(1));
            String[] fkCols = m.group(2).split(",");
            String refTable = cleanName(m.group(3));
            String[] refCols = m.group(4).split(",");

            for (int i = 0; i < fkCols.length && i < refCols.length; i++) {
                relationships.add(RelationshipInfo.builder()
                        .sourceTable(tableName)
                        .sourceColumn(cleanName(fkCols[i].trim()))
                        .targetTable(refTable)
                        .targetColumn(cleanName(refCols[i].trim()))
                        .relationshipType("MANY_TO_ONE")
                        .build());
            }
        }
    }

    private ColumnInfo parseColumnRegex(String def) {
        Matcher m = COL_PATTERN.matcher(def.trim());
        if (!m.find()) return null;

        String colName = cleanName(m.group(1));
        String dataType = m.group(2).toUpperCase();

        // 예약어가 컬럼명으로 오인되는 경우 방지
        if (CONSTRAINT_KEYWORDS.contains(colName.toUpperCase())) return null;

        String sizeStr = m.group(3);
        String rest = m.group(4) != null ? m.group(4) : "";
        String restUpper = rest.toUpperCase();

        int columnSize = 0;
        if (sizeStr != null) {
            try {
                columnSize = Integer.parseInt(sizeStr.split(",")[0].trim());
            } catch (NumberFormatException ignored) {
            }
        }

        boolean isPk = restUpper.contains("PRIMARY KEY");
        boolean nullable = !restUpper.contains("NOT NULL");

        String comment = null;
        Matcher commentM = COMMENT_VALUE.matcher(def);
        if (commentM.find()) {
            comment = commentM.group(1);
        }

        return ColumnInfo.builder()
                .columnName(colName)
                .dataType(dataType)
                .columnSize(columnSize)
                .nullable(nullable)
                .primaryKey(isPk)
                .comment(comment)
                .build();
    }

    // ========== 유틸리티 ==========

    private String removeComments(String sql) {
        String result = MYSQL_CONDITIONAL_COMMENT.matcher(sql).replaceAll("");
        result = BLOCK_COMMENT.matcher(result).replaceAll("");
        result = LINE_COMMENT.matcher(result).replaceAll("");
        return result;
    }

    private List<String> splitStatements(String sql) {
        List<String> result = new ArrayList<>();
        StringBuilder current = new StringBuilder();
        boolean inSingleQuote = false;
        boolean inDoubleQuote = false;

        for (int i = 0; i < sql.length(); i++) {
            char c = sql.charAt(i);

            if (c == '\'' && !inDoubleQuote) {
                if (inSingleQuote && i + 1 < sql.length() && sql.charAt(i + 1) == '\'') {
                    current.append("''");
                    i++;
                    continue;
                }
                inSingleQuote = !inSingleQuote;
            } else if (c == '"' && !inSingleQuote) {
                inDoubleQuote = !inDoubleQuote;
            }

            if (c == ';' && !inSingleQuote && !inDoubleQuote) {
                String stmt = current.toString().trim();
                if (!stmt.isEmpty()) result.add(stmt);
                current.setLength(0);
            } else {
                current.append(c);
            }
        }

        String last = current.toString().trim();
        if (!last.isEmpty()) result.add(last);
        return result;
    }

    private String extractParenthesizedBody(String sql, int openParenIndex) {
        int depth = 0;
        for (int i = openParenIndex; i < sql.length(); i++) {
            char c = sql.charAt(i);
            if (c == '(') depth++;
            else if (c == ')') {
                depth--;
                if (depth == 0) return sql.substring(openParenIndex + 1, i);
            }
        }
        return null;
    }

    private List<String> splitByCommaRespectingParens(String body) {
        List<String> result = new ArrayList<>();
        StringBuilder current = new StringBuilder();
        int depth = 0;
        boolean inQuote = false;

        for (int i = 0; i < body.length(); i++) {
            char c = body.charAt(i);

            if (c == '\'') {
                if (inQuote && i + 1 < body.length() && body.charAt(i + 1) == '\'') {
                    current.append("''");
                    i++;
                    continue;
                }
                inQuote = !inQuote;
            }

            if (!inQuote) {
                if (c == '(') depth++;
                else if (c == ')') depth--;
                else if (c == ',' && depth == 0) {
                    String item = current.toString().trim();
                    if (!item.isEmpty()) result.add(item);
                    current.setLength(0);
                    continue;
                }
            }
            current.append(c);
        }

        String last = current.toString().trim();
        if (!last.isEmpty()) result.add(last);
        return result;
    }

    private String extractFirstWord(String def) {
        String cleaned = def.replace("`", "").replace("\"", "").replace("[", "").trim();
        String[] parts = cleaned.split("\\s+", 2);
        return parts[0].toUpperCase();
    }

    private void addFkRelationship(String srcTable, List<String> fkCols,
                                   String refTable, List<String> refCols,
                                   List<RelationshipInfo> relationships) {
        for (int i = 0; i < fkCols.size(); i++) {
            String refCol = (refCols != null && i < refCols.size()) ? cleanName(refCols.get(i)) : "id";
            relationships.add(RelationshipInfo.builder()
                    .sourceTable(srcTable)
                    .sourceColumn(cleanName(fkCols.get(i)))
                    .targetTable(refTable)
                    .targetColumn(refCol)
                    .relationshipType("MANY_TO_ONE")
                    .build());
        }
    }

    private void addPkFromRegex(Matcher m, Set<String> primaryKeys) {
        for (String col : m.group(1).split(",")) {
            primaryKeys.add(cleanName(col.trim()));
        }
    }

    private void addFkFromRegex(Matcher m, String tableName, List<RelationshipInfo> relationships) {
        String[] fkCols = m.group(1).split(",");
        String refTable = cleanName(m.group(2));
        String[] refCols = m.group(3).split(",");

        for (int i = 0; i < fkCols.length && i < refCols.length; i++) {
            relationships.add(RelationshipInfo.builder()
                    .sourceTable(tableName)
                    .sourceColumn(cleanName(fkCols[i].trim()))
                    .targetTable(refTable)
                    .targetColumn(cleanName(refCols[i].trim()))
                    .relationshipType("MANY_TO_ONE")
                    .build());
        }
    }

    private String extractCommentFromSpecs(List<String> specs) {
        for (int i = 0; i < specs.size() - 1; i++) {
            if ("COMMENT".equalsIgnoreCase(specs.get(i))) {
                return specs.get(i + 1).replace("'", "").replace("\"", "");
            }
        }
        return null;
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

    private String cleanName(String name) {
        if (name == null) return null;
        return name.replace("`", "").replace("\"", "").replace("[", "").replace("]", "").trim();
    }

    public record ParseResult(List<TableInfo> tables, List<RelationshipInfo> relationships) {}
}
