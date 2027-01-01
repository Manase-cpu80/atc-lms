package db.migration;

import java.sql.Connection;
import java.sql.DatabaseMetaData;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.Statement;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;
import org.flywaydb.core.api.migration.BaseJavaMigration;
import org.flywaydb.core.api.migration.Context;

/** Removes only the obsolete single-column unique title constraint, preserving course rows. */
public class V4__Remove_legacy_course_title_constraint extends BaseJavaMigration {
    @Override
    public void migrate(Context context) throws Exception {
        Connection connection = context.getConnection();
        DatabaseMetaData metadata = connection.getMetaData();
        Table table = findCourseTable(metadata, connection);
        if (table == null) return;
        Map<String, Set<String>> uniqueIndexes = new LinkedHashMap<>();
        try (ResultSet indexes =
                metadata.getIndexInfo(
                        connection.getCatalog(), table.schema(), table.name(), true, false)) {
            while (indexes.next()) {
                String indexName = indexes.getString("INDEX_NAME");
                String columnName = indexes.getString("COLUMN_NAME");
                if (indexName != null && columnName != null) {
                    uniqueIndexes
                            .computeIfAbsent(indexName, ignored -> new LinkedHashSet<>())
                            .add(columnName);
                }
            }
        }
        String tableName = qualify(table.schema(), table.name(), metadata);
        for (Map.Entry<String, Set<String>> index : uniqueIndexes.entrySet()) {
            if (index.getValue().size() == 1
                    && index.getValue().iterator().next().equalsIgnoreCase("title")) {
                String constraintName =
                        findConstraintName(connection, metadata, table, index.getKey());
                try (Statement statement = connection.createStatement()) {
                    statement.execute(
                            "ALTER TABLE "
                                    + tableName
                                    + " DROP CONSTRAINT "
                                    + quote(constraintName, metadata));
                }
            }
        }
    }

    private static Table findCourseTable(DatabaseMetaData metadata, Connection connection)
            throws Exception {
        try (ResultSet tables =
                metadata.getTables(connection.getCatalog(), null, "%", new String[] {"TABLE"})) {
            while (tables.next()) {
                String name = tables.getString("TABLE_NAME");
                if ("courses".equalsIgnoreCase(name))
                    return new Table(tables.getString("TABLE_SCHEM"), name);
            }
        }
        return null;
    }

    private static String findConstraintName(
            Connection connection, DatabaseMetaData metadata, Table table, String indexName)
            throws Exception {
        if (!metadata.getDatabaseProductName().equalsIgnoreCase("H2")) return indexName;
        String query =
                "SELECT CONSTRAINT_NAME FROM INFORMATION_SCHEMA.TABLE_CONSTRAINTS WHERE TABLE_SCHEMA = ? AND TABLE_NAME = ? AND INDEX_NAME = ?";
        try (PreparedStatement statement = connection.prepareStatement(query)) {
            statement.setString(1, table.schema());
            statement.setString(2, table.name());
            statement.setString(3, indexName);
            try (ResultSet constraints = statement.executeQuery()) {
                if (constraints.next()) return constraints.getString("CONSTRAINT_NAME");
            }
        }
        throw new IllegalStateException("Could not resolve legacy unique course title constraint");
    }

    private static String qualify(String schema, String table, DatabaseMetaData metadata)
            throws Exception {
        return schema == null || schema.isBlank()
                ? quote(table, metadata)
                : quote(schema, metadata) + "." + quote(table, metadata);
    }

    private static String quote(String identifier, DatabaseMetaData metadata) throws Exception {
        String quote = metadata.getIdentifierQuoteString().strip();
        return quote.isEmpty()
                ? identifier
                : quote + identifier.replace(quote, quote + quote) + quote;
    }

    private record Table(String schema, String name) {}
}
