package com.example.autoerd.service;

import com.example.autoerd.dto.RelationshipInfo;
import com.example.autoerd.dto.TableInfo;

import java.sql.Connection;
import java.util.List;

public interface SchemaReader {

    List<TableInfo> readTables(Connection connection, String schema);

    List<RelationshipInfo> readRelationships(Connection connection, String schema);
}
