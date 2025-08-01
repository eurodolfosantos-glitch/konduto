import com.google.gson.Gson;
import database.DatabaseConnection;
import model.CreditCard;
import model.Features;
import model.Transaction;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Method;
import java.sql.Connection;
import java.sql.SQLException;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.fail;

class FraudDetectionFeaturesTest {
    
    private Gson gson;
    
    @BeforeEach
    void setUp() {
        gson = new Gson();
    }
    
    @Test
    @DisplayName("Should calculate features successfully with valid transaction")
    void testCalculateFeaturesValidTransaction() {
        String transactionJson = "{\"total_amount\": 87.99, \"cpf\": \"94548325069\", \"cc\": {\"bin\": \"548110\", \"last4\": \"2104\"}}";
        
        String result = FraudDetectionFeatures.calculateFeatures(transactionJson);
        
        assertNotNull(result);
        assertNotEquals("{}", result);
        
        Features features = gson.fromJson(result, Features.class);
        assertEquals(87.99, features.TOTAL_AMOUNT);
        assertEquals(0.0, features.CPF_RATING);
        assertEquals(3.0, features.CC_SCORE);
    }
    
    @Test
    @DisplayName("Should handle invalid JSON gracefully")
    void testCalculateFeaturesInvalidJson() {
        String invalidJson = "{invalid json}";
        
        String result = FraudDetectionFeatures.calculateFeatures(invalidJson);
        
        assertEquals("{}", result);
    }
    
    @Test
    @DisplayName("Should handle null input")
    void testCalculateFeaturesNullInput() {
        String result = FraudDetectionFeatures.calculateFeatures(null);
        
        assertEquals("{}", result);
    }
    
    @Test
    @DisplayName("Should handle empty JSON")
    void testCalculateFeaturesEmptyJson() {
        String emptyJson = "{}";
        
        String result = FraudDetectionFeatures.calculateFeatures(emptyJson);
        
        assertNotNull(result);
    }
    
    @Test
    @DisplayName("Should calculate CPF rating for good CPF")
    void testCalculateCpfRatingGood() throws Exception {
        Method method = FraudDetectionFeatures.class.getDeclaredMethod("calculateCpfRating", String.class);
        method.setAccessible(true);
        
        Double result = (Double) method.invoke(null, "94548325069");
        
        assertEquals(0.0, result);
    }
    
    @Test
    @DisplayName("Should calculate CPF rating for unknown CPF")
    void testCalculateCpfRatingUnknown() throws Exception {
        Method method = FraudDetectionFeatures.class.getDeclaredMethod("calculateCpfRating", String.class);
        method.setAccessible(true);
        
        Double result = (Double) method.invoke(null, "12345678901");
        
        assertNull(result);
    }
    
    @Test
    @DisplayName("Should calculate CC score from database")
    void testCalculateCcScoreFromDatabase() throws Exception {
        String transactionJson = "{\"total_amount\": 100.0, \"cpf\": \"12345678901\", \"cc\": {\"bin\": \"548110\", \"last4\": \"2104\"}}";
        Transaction transaction = gson.fromJson(transactionJson, Transaction.class);
        
        Method method = FraudDetectionFeatures.class.getDeclaredMethod("calculateCcScore", CreditCard.class);
        method.setAccessible(true);
        
        Double result = (Double) method.invoke(null, transaction.cc);
        
        assertEquals(3.0, result);
    }
    
    @Test
    @DisplayName("Should calculate CC score for unknown card using simulation")
    void testCalculateCcScoreUnknownCard() throws Exception {
        String transactionJson = "{\"total_amount\": 100.0, \"cpf\": \"12345678901\", \"cc\": {\"bin\": \"999999\", \"last4\": \"9999\"}}";
        Transaction transaction = gson.fromJson(transactionJson, Transaction.class);
        
        Method method = FraudDetectionFeatures.class.getDeclaredMethod("calculateCcScore", CreditCard.class);
        method.setAccessible(true);
        
        Double result = (Double) method.invoke(null, transaction.cc);
        
        assertEquals(0.0, result);
    }
    

    
    @Test
    @DisplayName("Should handle different transaction amounts")
    void testDifferentTransactionAmounts() {
        String[] amounts = {"0.01", "999.99", "1000000.0"};
        
        for (String amount : amounts) {
            String transactionJson = "{\"total_amount\": " + amount + ", \"cpf\": \"94548325069\", \"cc\": {\"bin\": \"548110\", \"last4\": \"2104\"}}";
            
            String result = FraudDetectionFeatures.calculateFeatures(transactionJson);
            Features features = gson.fromJson(result, Features.class);
            
            assertEquals(Double.parseDouble(amount), features.TOTAL_AMOUNT);
        }
    }
    
    @Test
    @DisplayName("Should handle different CPF formats")
    void testDifferentCpfFormats() throws Exception {
        Method method = FraudDetectionFeatures.class.getDeclaredMethod("calculateCpfRating", String.class);
        method.setAccessible(true);
        
        String[] cpfs = {"94548325069", "12345678901", "00000000000"};
        
        for (String cpf : cpfs) {
            Double result = (Double) method.invoke(null, cpf);
            
            assertTrue(result == null || result.equals(0.0) || result.equals(1.0));
        }
    }
    
    @Test
    @DisplayName("Should handle different credit card numbers")
    void testDifferentCreditCardNumbers() throws Exception {
        Method method = FraudDetectionFeatures.class.getDeclaredMethod("calculateCcScore", CreditCard.class);
        method.setAccessible(true);
        
        String[][] cards = {
            {"548110", "2104"},
            {"411111", "1111"},
            {"555555", "5555"}
        };
        
        for (String[] card : cards) {
            CreditCard cc = new CreditCard();
            cc.bin = card[0];
            cc.last4 = card[1];
            
            Double result = (Double) method.invoke(null, cc);
            
            assertNotNull(result);
            assertTrue(result >= -2.0 && result <= 5.0);
        }
    }
    

    
    @Test
    @DisplayName("Should return empty map for unknown credit card")
    void testSimulateDbQueryUnknownCard() throws Exception {
        Method method = FraudDetectionFeatures.class.getDeclaredMethod("simulateDbQuery", String.class);
        method.setAccessible(true);
        
        @SuppressWarnings("unchecked")
        Map<String, String> result = (Map<String, String>) method.invoke(null, "999999-9999");
        
        assertTrue(result.isEmpty());
    }
    
    @Test
    @DisplayName("Should handle malformed transaction JSON")
    void testMalformedTransactionJson() {
        String[] malformedJsons = {
            "{\"total_amount\": \"not_a_number\", \"cpf\": \"94548325069\", \"cc\": {\"bin\": \"548110\", \"last4\": \"2104\"}}",
            "{\"cpf\": \"94548325069\", \"cc\": {\"bin\": \"548110\", \"last4\": \"2104\"}}",
            "{\"total_amount\": 87.99, \"cc\": {\"bin\": \"548110\", \"last4\": \"2104\"}}",
            "{\"total_amount\": 87.99, \"cpf\": \"94548325069\"}"
        };
        
        for (String malformedJson : malformedJsons) {
            String result = FraudDetectionFeatures.calculateFeatures(malformedJson);
            
            assertTrue(result.equals("{}") || gson.fromJson(result, Features.class) != null);
        }
    }
    

    
    @Test
    @DisplayName("Should handle edge case amounts")
    void testEdgeCaseAmounts() {
        String[] edgeCases = {
            "{\"total_amount\": 0, \"cpf\": \"94548325069\", \"cc\": {\"bin\": \"548110\", \"last4\": \"2104\"}}",
            "{\"total_amount\": -100, \"cpf\": \"94548325069\", \"cc\": {\"bin\": \"548110\", \"last4\": \"2104\"}}",
            "{\"total_amount\": 999999.99, \"cpf\": \"94548325069\", \"cc\": {\"bin\": \"548110\", \"last4\": \"2104\"}}"
        };
        
        for (String testCase : edgeCases) {
            String result = FraudDetectionFeatures.calculateFeatures(testCase);
            
            assertNotNull(result);
            assertNotEquals("{}", result);
        }
    }
    
    @Test
    @DisplayName("Should handle integration test with complete flow")
    void testCompleteIntegrationFlow() {
        String transactionJson = "{\"total_amount\": 150.75, \"cpf\": \"94548325069\", \"cc\": {\"bin\": \"548110\", \"last4\": \"2104\"}}";
        
        String result = FraudDetectionFeatures.calculateFeatures(transactionJson);
        
        assertNotNull(result);
        assertNotEquals("{}", result);
        
        Features features = gson.fromJson(result, Features.class);
        
        assertNotNull(features.TOTAL_AMOUNT);
        assertEquals(150.75, features.TOTAL_AMOUNT);
        
        assertNotNull(features.CPF_RATING);
        assertEquals(0.0, features.CPF_RATING);
        
        assertNotNull(features.CC_SCORE);
        assertEquals(3.0, features.CC_SCORE);
        
        assertTrue(result.contains("TOTAL_AMOUNT"));
        assertTrue(result.contains("CPF_RATING"));
        assertTrue(result.contains("CC_SCORE"));
    }
    
    @Test
    @DisplayName("Should test database connection functionality")
    void testDatabaseConnectionFunctionality() {
        DatabaseConnection dbConnection = new DatabaseConnection();
        Connection conn = dbConnection.getConnection();
        
        assertNotNull(conn, "Database connection should not be null");
        
        try {
            assertFalse(conn.isClosed(), "Database connection should be open");
            conn.close();
        } catch (SQLException e) {
            fail("Database connection operations should not throw exceptions: " + e.getMessage());
        }
    }
}
