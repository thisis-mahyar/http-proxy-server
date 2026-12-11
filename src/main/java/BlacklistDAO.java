import java.sql.*;
import java.sql.Connection;

public class BlacklistDAO {
    private final String databaseUrl;

    public BlacklistDAO(String databaseUrl) {
        this.databaseUrl = databaseUrl;
    }

    boolean isBlocked(String url) {
        String query = "SELECT url FROM blacklist WHERE ? LIKE url";

        try (
                Connection connection = DriverManager.getConnection(databaseUrl);
                PreparedStatement preparedStatement = connection.prepareStatement(query);
        ) {
            preparedStatement.setString(1, url);

            try (ResultSet resultSet = preparedStatement.executeQuery()) {
                return resultSet.next();
            }

        } catch (SQLException e) {
            throw new RuntimeException(e);
        }
    }
}
