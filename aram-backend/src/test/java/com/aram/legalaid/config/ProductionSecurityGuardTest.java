package com.aram.legalaid.config;

import org.junit.jupiter.api.Test;
import org.springframework.boot.DefaultApplicationArguments;
import org.springframework.test.util.ReflectionTestUtils;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

public class ProductionSecurityGuardTest {

    @Test
    public void guardRejectsH2LocalhostRootAndDefaultSecretsInProd() {
        ProductionSecurityGuard guard = new ProductionSecurityGuard();
        ReflectionTestUtils.setField(guard, "datasourceUrl", "jdbc:h2:mem:aram_db");
        ReflectionTestUtils.setField(guard, "datasourceUsername", "root");
        ReflectionTestUtils.setField(guard, "jwtSecret", "short");
        ReflectionTestUtils.setField(guard, "encryptionKey", "ARAMLegalAidEncryptionSecretKey2026");
        ReflectionTestUtils.setField(guard, "internalToken", "test-internal-token-32-chars-long-secure!");
        ReflectionTestUtils.setField(guard, "aiServiceUrl", "http://127.0.0.1:8000");
        ReflectionTestUtils.setField(guard, "mongoLogsEnabled", true);
        ReflectionTestUtils.setField(guard, "mongoUri", "mongodb://localhost:27017/aram_logs");
        ReflectionTestUtils.setField(guard, "swaggerEnabled", true);

        IllegalStateException ex = assertThrows(
                IllegalStateException.class,
                () -> guard.run(new DefaultApplicationArguments())
        );
        assertTrue(ex.getMessage().contains("H2 is forbidden"));
        assertTrue(ex.getMessage().contains("non-root"));
        assertTrue(ex.getMessage().contains("APP_ENCRYPTION_KEY"));
        assertTrue(ex.getMessage().contains("INTERNAL_API_TOKEN"));
        assertTrue(ex.getMessage().contains("AI_SERVICE_URL"));
        assertTrue(ex.getMessage().contains("MONGO_URI"));
    }

    @Test
    public void guardAllowsIndependentAuthenticatedProdConfig() {
        ProductionSecurityGuard guard = new ProductionSecurityGuard();
        ReflectionTestUtils.setField(guard, "datasourceUrl", "jdbc:mysql://mysql-prod.internal:3306/aram_db?useSSL=true");
        ReflectionTestUtils.setField(guard, "datasourceUsername", "aram_app");
        ReflectionTestUtils.setField(guard, "jwtSecret", "a9Kx!Qp2Lm8Zr4Tv6Wy1Bn7Df3Gh5Jk0Rs9Uv");
        ReflectionTestUtils.setField(guard, "encryptionKey", "UniqueAes256SecretKeyValueForProd2026!");
        ReflectionTestUtils.setField(guard, "internalToken", "UniqueInternalToken32PlusCharsSecure9988");
        ReflectionTestUtils.setField(guard, "aiServiceUrl", "http://ai-service:8000");
        ReflectionTestUtils.setField(guard, "mongoLogsEnabled", true);
        ReflectionTestUtils.setField(guard, "mongoUri", "mongodb://aram_mongo:secret@mongodb:27017/aram_ai_logs?authSource=admin");
        ReflectionTestUtils.setField(guard, "swaggerEnabled", false);
        ReflectionTestUtils.setField(guard, "h2ConsoleEnabled", false);

        assertDoesNotThrow(() -> guard.run(new DefaultApplicationArguments()));
    }
}
