
package utils;

import java.sql.Connection;
import java.sql.SQLException;

import javax.sql.DataSource;

import com.mysql.cj.jdbc.MysqlDataSource;

public class SQLUtils {

	public static DataSource getDataSource() {
		MysqlDataSource mysqlDS = new MysqlDataSource();
        DatabaseConfig config = DatabaseConfig.load();
        mysqlDS.setURL(config.url());
        mysqlDS.setUser(config.username());
        mysqlDS.setPassword(config.password());
		return new FxSafeDataSource(mysqlDS);
	}

	public static Connection getConnection() {
		Connection connection = null;
		try {
			connection = getDataSource().getConnection();
		} catch (SQLException e) {
			printSQLException(e);
			System.out.println("Connect database failed");
		}
		return connection;
	}

	public static void closeConnection(Connection connection) {
		try {
			if (connection != null) {
				connection.close();
				connection = null;
			}
		} catch (SQLException e) {
			printSQLException(e);
		}
	}

    public static void reportFailure(Exception ex) {
        if (ex instanceof SQLException sql) printSQLException(sql);
        else System.err.println("Database operation failed: " + ex.getClass().getSimpleName());
    }

    public static void printSQLException(SQLException ex) {
        // SQLException messages can contain row data or connection credentials.
        System.err.println("Database operation failed (SQLState=" + ex.getSQLState()
                + ", code=" + ex.getErrorCode() + "). Check the external JDBC configuration.");
    }
}
