import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;

/**
 * Opens JDBC connections to the PostgreSQL gym database.
 * Connection settings are read from environment variables with local defaults:
 *   DB_URL      (default: jdbc:postgresql://localhost:5432/gym_db)
 *   DB_USER     (default: postgres)
 *   DB_PASSWORD (default: postgres)
 */
public final class Database {

    private static final String URL = env(
            "DB_URL",
            "jdbc:postgresql://localhost:5432/gym_db"
    );
    private static final String USER = env("DB_USER", "postgres");
    private static final String PASSWORD = env("DB_PASSWORD", "postgres");

    private Database() { }

    /** Opens a new connection. The caller owns it and must close it. */
    public static Connection connect() throws SQLException {
        return DriverManager.getConnection(URL, USER, PASSWORD);
    }

    public static String describe() {
        return URL + " (user " + USER + ")";
    }

    private static String env(String name, String defaultValue) {
        String value = System.getenv(name);
        return value == null || value.isBlank() ? defaultValue : value;
    }
}