package com.aram.legalaid.config;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;

/**
 * Enforces fail-closed production deployment checks at startup so the backend
 * never silently runs on H2, localhost databases/services, root accounts, or
 * development fallback secrets when the "prod" or "production" profile is active.
 */
@Component
@Profile({"prod", "production"})
@Order(Ordered.HIGHEST_PRECEDENCE)
public class ProductionSecurityGuard implements ApplicationRunner {

    @Value("${spring.datasource.url:}")
    private String datasourceUrl;

    @Value("${spring.datasource.username:}")
    private String datasourceUsername;

    @Value("${app.jwt.secret:}")
    private String jwtSecret;

    @Value("${app.encryption.key:}")
    private String encryptionKey;

    @Value("${app.internal-token:}")
    private String internalToken;

    @Value("${ai.service.url:}")
    private String aiServiceUrl;

    @Value("${ai.logs.mongodb.enabled:false}")
    private boolean mongoLogsEnabled;

    @Value("${spring.data.mongodb.uri:}")
    private String mongoUri;

    @Value("${spring.h2.console.enabled:false}")
    private boolean h2ConsoleEnabled;

    @Value("${springdoc.swagger-ui.enabled:false}")
    private boolean swaggerEnabled;

    @Value("${app.seed.enabled:false}")
    private boolean seedEnabled;

    @Override
    public void run(ApplicationArguments args) {
        List<String> violations = new ArrayList<>();

        if (seedEnabled) {
            violations.add("app.seed.enabled must be false in production (demo seeding is forbidden)");
        }

        String dsLower = datasourceUrl == null ? "" : datasourceUrl.toLowerCase();
        if (dsLower.isBlank() || dsLower.contains("jdbc:h2:") || !dsLower.contains("jdbc:mysql:")) {
            violations.add("spring.datasource.url must target MySQL (H2 is forbidden in production)");
        }
        if (dsLower.contains("://localhost") || dsLower.contains("://127.0.0.1")) {
            violations.add("spring.datasource.url cannot target localhost/127.0.0.1 in production");
        }
        if ("root".equalsIgnoreCase(datasourceUsername == null ? "" : datasourceUsername.trim())) {
            violations.add("spring.datasource.username must use a least-privilege non-root account in production");
        }
        if (h2ConsoleEnabled) {
            violations.add("spring.h2.console.enabled must be false in production");
        }
        if (swaggerEnabled) {
            violations.add("springdoc.swagger-ui.enabled must be false in production");
        }
        if (jwtSecret == null || jwtSecret.trim().length() < 32
                || jwtSecret.contains("your_super_secret")
                || jwtSecret.contains("replace_with")) {
            violations.add("JWT_SECRET must be set to a cryptographically strong value (>= 32 chars)");
        }
        if (encryptionKey == null || encryptionKey.trim().length() < 16
                || "ARAMLegalAidEncryptionSecretKey2026".equals(encryptionKey.trim())
                || encryptionKey.contains("replace_with")) {
            violations.add("APP_ENCRYPTION_KEY must be set to a unique production secret (cannot use dev default)");
        }
        if (internalToken == null || internalToken.trim().length() < 32
                || "test-internal-token-32-chars-long-secure!".equals(internalToken.trim())
                || "aram-secret-token-2026".equals(internalToken.trim())
                || internalToken.contains("replace_with")) {
            violations.add("INTERNAL_API_TOKEN must be set to a unique 32+ char secret");
        }
        String aiLower = aiServiceUrl == null ? "" : aiServiceUrl.toLowerCase();
        if (aiLower.isBlank() || aiLower.contains("localhost") || aiLower.contains("127.0.0.1")) {
            violations.add("AI_SERVICE_URL must target an independent/container service host (not localhost/127.0.0.1)");
        }
        if (mongoLogsEnabled) {
            String mLower = mongoUri == null ? "" : mongoUri.toLowerCase();
            if (mLower.isBlank() || mLower.contains("localhost") || mLower.contains("127.0.0.1") || !mLower.contains("@")) {
                violations.add("MONGO_URI must target an authenticated independent MongoDB instance when Mongo logging is enabled");
            }
        }

        if (!violations.isEmpty()) {
            throw new IllegalStateException("Production startup aborted due to insecure/local configuration: " + String.join("; ", violations));
        }
    }
}
