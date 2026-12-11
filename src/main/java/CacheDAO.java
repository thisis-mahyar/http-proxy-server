import java.sql.*;
import java.sql.Connection;

public class CacheDAO {
    private final String databaseUrl;

    public CacheDAO(String databaseUrl) {
        this.databaseUrl = databaseUrl;
    }

    public byte[] get(String url) {
        String query = "SELECT content FROM caches WHERE url = ?";

        try (
                Connection connection = DriverManager.getConnection(databaseUrl);
                PreparedStatement preparedStatement = connection.prepareStatement(query);
        ) {
            preparedStatement.setString(1, url);

            try (ResultSet resultSet = preparedStatement.executeQuery()) {
                if (resultSet.next()) {
                    System.out.println("HEY YO! I FOUND THIS FROM CACHE");
                    return resultSet.getBytes(1);
                }
            }

            return null;
        } catch (SQLException e) {
            throw new RuntimeException(e);
        }
    }

    public void put(String url, byte[] data) {
        String query = "INSERT OR REPLACE INTO caches (url, content) VALUES (?, ?)";

        try (
                Connection connection = DriverManager.getConnection(databaseUrl);
                PreparedStatement preparedStatement = connection.prepareStatement(query);
        ) {
            preparedStatement.setString(1, url);
            preparedStatement.setBytes(2, data);

            preparedStatement.executeUpdate();

            System.out.println("HEY YO! I PUT THIS INTO CACHE");
        } catch (SQLException e) {
            throw new RuntimeException(e);
        }
    }
}