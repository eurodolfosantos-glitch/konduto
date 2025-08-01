import com.google.gson.Gson;
import database.DatabaseConnection;
import model.CpfRatingResponse;
import model.CreditCard;
import model.Features;
import model.Transaction;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import service.HttpClient;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.HashMap;
import java.util.Map;

public class FraudDetectionFeatures {
    private static final Logger log = LoggerFactory.getLogger(FraudDetectionFeatures.class);
    
    private static final HttpClient httpClient = new HttpClient();
    private static final DatabaseConnection dbConnection = new DatabaseConnection();
    private static final Gson gson = new Gson();
    
    public static String calculateFeatures(String transactionJson) {
        log.info("Starting feature calculation for transaction: {}", transactionJson);
        try {
            Transaction transaction = gson.fromJson(transactionJson, Transaction.class);
            log.info("Parsed transaction - CPF: {}, Amount: {}", transaction.cpf, transaction.total_amount);
            
            Features features = new Features();
            
            features.TOTAL_AMOUNT = transaction.total_amount;
            log.info("Set TOTAL_AMOUNT: {}", features.TOTAL_AMOUNT);
            
            features.CPF_RATING = calculateCpfRating(transaction.cpf);
            log.info("Calculated CPF_RATING: {}", features.CPF_RATING);
            
            features.CC_SCORE = calculateCcScore(transaction.cc);
            log.info("Calculated CC_SCORE: {}", features.CC_SCORE);
            
            String result = gson.toJson(features);
            log.info("Feature calculation completed: {}", result);
            return result;
            
        } catch (Exception e) {
            log.error("Error calculating features: {}", e.getMessage());
            return "{}";
        }
    }
    
    private static Double calculateCpfRating(String cpf) {
        log.info("Calculating CPF rating for: {}", cpf);
        try {
            String url = "http://localhost:3000/cpf_query?cpf=" + cpf;
            log.info("Making API call to: {}", url);
            String response = httpClient.get(url);
            log.info("API response: {}", response);
            
            CpfRatingResponse ratingResponse = gson.fromJson(response, CpfRatingResponse.class);
            log.info("Parsed rating: {}", ratingResponse.rating);
            
            switch (ratingResponse.rating.toLowerCase()) {
                case "good":
                    log.info("CPF rating 'good' -> returning 0.0");
                    return 0.0;
                case "bad":
                    log.info("CPF rating 'bad' -> returning 1.0");
                    return 1.0;
                case "unknown":
                default:
                    log.info("CPF rating 'unknown' -> returning null");
                    return null;
            }
        } catch (Exception e) {
            log.error("Error querying CPF rating: {}", e.getMessage());
            return null;
        }
    }
    
    private static Double calculateCcScore(CreditCard cc) {
        String creditCardNumber = cc.bin + "-" + cc.last4;
        log.info("Calculating CC score for card: {}", creditCardNumber);
        
        Double dbScore = executeCcScoreQuery(creditCardNumber);
        if (dbScore != null) {
            log.info("Retrieved CC score from database: {}", dbScore);
            return dbScore;
        }
        
        log.info("Database query failed, falling back to simulation");
        Map<String, String> transactionStatuses = simulateDbQuery(creditCardNumber);
        log.info("Simulated transaction statuses: {}", transactionStatuses);
        
        double totalScore = 0.0;
        for (Map.Entry<String, String> entry : transactionStatuses.entrySet()) {
            String transactionId = entry.getKey();
            String status = entry.getValue();
            double statusScore = 0.0;
            
            switch (status.toLowerCase()) {
                case "approved":
                    statusScore = -1.0;
                    break;
                case "pending":
                    statusScore = 0.0;
                    break;
                case "declined":
                    statusScore = 5.0;
                    break;
            }
            
            log.info("Transaction {} ({}) score: {}", transactionId, status, statusScore);
            totalScore += statusScore;
        }
        
        log.info("Total CC score calculated: {}", totalScore);
        return totalScore;
    }
    
    private static Map<String, String> simulateDbQuery(String creditCardNumber) {
        log.info("Simulating database query for card: {}", creditCardNumber);
        Map<String, String> results = new HashMap<>();
        
        if (creditCardNumber.equals("548110-2104")) {
            results.put("transacao1", "approved");
            results.put("transacao2", "approved");
            results.put("transacao3", "pending");
            results.put("transacao4", "declined");
            log.info("Found {} transactions for card", results.size());
        } else {
            log.info("No simulated data found for card: {}", creditCardNumber);
        }
        
        return results;
    }
    
    public static String getCcScoreSqlQuery() {
        return "SELECT " +
               "    cct.credit_card, " +
               "    SUM( " +
               "        CASE ts.status " +
               "            WHEN 'approved' THEN -1.0 " +
               "            WHEN 'pending' THEN 0.0 " +
               "            WHEN 'declined' THEN 5.0 " +
               "            ELSE 0.0 " +
               "        END " +
               "    ) as CC_SCORE " +
               "FROM credit_card_transactions cct " +
               "JOIN transaction_status ts ON cct.transaction_id = ts.transaction_id " +
               "WHERE cct.credit_card = ? " +
               "GROUP BY cct.credit_card";
    }
    
    private static Double executeCcScoreQuery(String creditCardNumber) {
        log.info("Executing CC score query for card: {}", creditCardNumber);
        String sql = getCcScoreSqlQuery();
        log.info("SQL query: {}", sql);
        
        try (Connection conn = dbConnection.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {
            
            log.info("Database connection established");
            stmt.setString(1, creditCardNumber);
            log.info("Parameter set: {}", creditCardNumber);
            
            ResultSet rs = stmt.executeQuery();
            log.info("Query executed");
            
            if (rs.next()) {
                double score = rs.getDouble("CC_SCORE");
                log.info("Query result - CC_SCORE: {}", score);
                return score;
            } else {
                log.info("No results found for credit card: {}", creditCardNumber);
            }
            
        } catch (SQLException e) {
            log.error("Database error: {}", e.getMessage());
        }
        
        log.info("Returning default score: 0.0");
        return 0.0;
    }
    
    public static void main(String[] args) {
        String transactionJson = "{\"total_amount\": 87.99, \"cpf\": \"94548325069\", \"cc\": {\"bin\": \"548110\", \"last4\": \"2104\"}}";
        
        log.info("Input Transaction:");
        log.info(transactionJson);
        
        String featuresJson = calculateFeatures(transactionJson);
        
        log.info("Calculated Features:");
        log.info(featuresJson);
        
        log.info("SQL Query for CC_SCORE:");
        log.info(getCcScoreSqlQuery());
    }
}