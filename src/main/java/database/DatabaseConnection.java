package database;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.sql.Statement;

public class DatabaseConnection {
    private static final Logger log = LoggerFactory.getLogger(DatabaseConnection.class);
    
    private static final String DB_URL = "jdbc:h2:mem:testdb;DB_CLOSE_DELAY=-1";
    private static final String USER = "sa";
    private static final String PASS = "";
    
    public Connection getConnection() {
        try {
            Connection conn = DriverManager.getConnection(DB_URL, USER, PASS);
            initializeTables(conn);
            return conn;
        } catch (SQLException e) {
            log.error("Database connection error: {}", e.getMessage());
            return null;
        }
    }
    
    private void initializeTables(Connection conn) {
        try (Statement stmt = conn.createStatement()) {
            stmt.execute("DROP TABLE IF EXISTS credit_card_transactions");
            stmt.execute("DROP TABLE IF EXISTS transaction_status");
            
            stmt.execute("CREATE TABLE credit_card_transactions (" +
                        "transaction_id VARCHAR(50) PRIMARY KEY, " +
                        "credit_card VARCHAR(50))");
            
            stmt.execute("CREATE TABLE transaction_status (" +
                        "transaction_id VARCHAR(50) PRIMARY KEY, " +
                        "status VARCHAR(20))");
            
            stmt.execute("INSERT INTO credit_card_transactions VALUES " +
                        "('transacao1', '548110-2104'), " +
                        "('transacao2', '548110-2104'), " +
                        "('transacao3', '548110-2104'), " +
                        "('transacao4', '548110-2104')");
            
            stmt.execute("INSERT INTO transaction_status VALUES " +
                        "('transacao1', 'approved'), " +
                        "('transacao2', 'approved'), " +
                        "('transacao3', 'pending'), " +
                        "('transacao4', 'declined')");
                        
        } catch (SQLException e) {
            log.error("Table initialization error: {}", e.getMessage());
        }
    }
}
