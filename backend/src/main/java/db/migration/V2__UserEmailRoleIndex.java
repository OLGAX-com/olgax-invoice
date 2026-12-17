package db.migration;


import org.flywaydb.core.api.migration.BaseJavaMigration;
import org.flywaydb.core.api.migration.Context;
import java.sql.Connection;
import java.sql.DatabaseMetaData;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

public class V2__UserEmailRoleIndex extends BaseJavaMigration {
    private static final String TABLE_NAME = "users";
    private static final String COMPOSITE_INDEX_NAME = "uk_users_email_role";

    @Override
    public void migrate(Context context) throws SQLException {
        Connection connection = context.getConnection();
        Map<String, List<String>> uniqueIndexes = readUniqueIndexes(connection);
        boolean hasEmailRoleIndex = false;
        List<String> emailOnlyIndexes = new ArrayList<>();

        for (Map.Entry<String, List<String>> index : uniqueIndexes.entrySet()) {
            List<String> columns = index.getValue();
            if (columns.size() == 1 && columns.get(0).equalsIgnoreCase("email")) {
                emailOnlyIndexes.add(index.getKey());
            }
            if (columns.size() == 2
                    && new HashSet<>(columns).equals(Set.of("email", "role"))) {
                hasEmailRoleIndex = true;
            }
        }

        try (Statement statement = connection.createStatement()) {
            for (String indexName : emailOnlyIndexes) {
                statement.execute("ALTER TABLE users DROP INDEX `" + indexName.replace("`", "``") + "`");
            }
            if (!hasEmailRoleIndex) {
                statement.execute("ALTER TABLE users ADD CONSTRAINT "
                        + COMPOSITE_INDEX_NAME + " UNIQUE (email, role)");
            }
        }
    }

    private Map<String, List<String>> readUniqueIndexes(Connection connection) throws SQLException {
        DatabaseMetaData metadata = connection.getMetaData();
        Map<String, Map<Short, String>> columnsByIndex = new HashMap<>();
        try (ResultSet indexes = metadata.getIndexInfo(connection.getCatalog(), null, TABLE_NAME, true, false)) {
            while (indexes.next()) {
                String indexName = indexes.getString("INDEX_NAME");
                String columnName = indexes.getString("COLUMN_NAME");
                if (indexName == null || columnName == null) {
                    continue;
                }
                short position = indexes.getShort("ORDINAL_POSITION");
                columnsByIndex.computeIfAbsent(indexName, ignored -> new HashMap<>())
                        .put(position, columnName.toLowerCase());
            }
        }

        Map<String, List<String>> uniqueIndexes = new HashMap<>();
        for (Map.Entry<String, Map<Short, String>> index : columnsByIndex.entrySet()) {
            uniqueIndexes.put(index.getKey(), index.getValue().entrySet().stream()
                    .sorted(Map.Entry.comparingByKey())
                    .map(Map.Entry::getValue)
                    .toList());
        }
        return uniqueIndexes;
    }
}
