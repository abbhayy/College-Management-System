import java.sql.*;
import javax.sql.rowset.CachedRowSet;
import javax.sql.rowset.RowSetProvider;
import javax.swing.JOptionPane;

/** Read-only queries and scoped updates use prepared statements and close JDBC resources. */
public final class conn {
    private conn() {}

    static Connection open() throws SQLException {
        String url = System.getenv().getOrDefault("CMS_DB_URL",
                "jdbc:mysql://localhost:3306/collegemanagementsystem?connectTimeout=5000&socketTimeout=10000");
        String user = System.getenv("CMS_DB_USER");
        String password = System.getenv("CMS_DB_PASSWORD");
        if (user == null || user.isBlank() || password == null) {
            throw new SQLException("Set CMS_DB_USER and CMS_DB_PASSWORD before launching.", "08001");
        }
        if (!url.startsWith("jdbc:mysql://")) {
            throw new SQLException("CMS_DB_URL must be a MySQL JDBC URL.", "08001");
        }
        return DriverManager.getConnection(url, user, password);
    }

    static void bind(PreparedStatement statement, Object... parameters) throws SQLException {
        for (int i = 0; i < parameters.length; i++) {
            statement.setObject(i + 1, parameters[i]);
        }
    }

    static CachedRowSet query(String sql, Object... parameters) throws SQLException {
        try (Connection db = open();
             PreparedStatement statement = db.prepareStatement(sql)) {
            bind(statement, parameters);
            try (ResultSet result = statement.executeQuery()) {
                CachedRowSet rows = RowSetProvider.newFactory().createCachedRowSet();
                rows.populate(result);
                return rows;
            }
        }
    }

    static int update(Connection db, String sql, Object... parameters) throws SQLException {
        try (PreparedStatement statement = db.prepareStatement(sql)) {
            bind(statement, parameters);
            return statement.executeUpdate();
        }
    }

    static int update(String sql, Object... parameters) throws SQLException {
        try (Connection db = open()) {
            return update(db, sql, parameters);
        }
    }

    @FunctionalInterface
    interface Transaction { void run(Connection db) throws SQLException; }

    static void transaction(Connection db, Transaction operation) throws SQLException {
        db.setAutoCommit(false);
        try {
            operation.run(db);
            db.commit();
        } catch (SQLException | RuntimeException e) {
            try { db.rollback(); } catch (SQLException rollback) { e.addSuppressed(rollback); }
            throw e;
        }
    }

    static void transaction(Transaction operation) throws SQLException {
        try (Connection db = open()) { transaction(db, operation); }
    }

    static void showError(Exception error) {
        // Do not print SQL parameters, credentials, or student data.
        String code = error instanceof SQLException ? ((SQLException) error).getSQLState() : null;
        String message = code != null && code.startsWith("08")
                ? "Database connection unavailable. Check MySQL and CMS_DB_* environment variables."
                : "Operation failed. Check the configuration or database schema.";
        System.err.println("College Management System: " + (code == null ? error.getClass().getSimpleName() : "SQLState " + code));
        JOptionPane.showMessageDialog(null, message, "College Management System", JOptionPane.ERROR_MESSAGE);
    }
}
