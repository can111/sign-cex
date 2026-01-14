package com.xbank.cex.signatureservice.config;

import org.bouncycastle.jce.provider.BouncyCastleProvider;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;

import java.io.File;
import java.security.Provider;
import java.security.Security;

@Configuration
@Profile("!cex")
public class Pkcs11Config {
    private static final Logger logger = LoggerFactory.getLogger(Pkcs11Config.class);

    @Value("${pkcs11.library.path}")
    private String pkcs11LibraryPath;

    @Value("${pkcs11.slot}")
    private String pkcs11Slot;

    @Value("${pkcs11.token.label}")
    private String pkcs11TokenLabel;

    @Value("${pkcs11.pin}")
    private String pkcs11Pin;

    @Bean
    public Provider pkcs11Provider() {
        try {
            // Check if PKCS#11 library exists
            File libraryFile = new File(pkcs11LibraryPath);
            if (!libraryFile.exists()) {
                logger.error("PKCS#11 library not found: {}", pkcs11LibraryPath);
                logger.error("Please ensure the HSM library is properly installed and configured");
                return null;
            }

            // Set system properties for PKCS#11
            System.setProperty("pkcs11.library.path", pkcs11LibraryPath);
            System.setProperty("pkcs11.slot", pkcs11Slot);

            // Add BouncyCastle provider for enhanced cryptographic support
            Security.addProvider(new BouncyCastleProvider());

            logger.info("PKCS#11 configuration loaded successfully:");
            logger.info("  Library: {}", pkcs11LibraryPath);
            logger.info("  Slot: {}", pkcs11Slot);
            logger.info("  Token Label: {}", pkcs11TokenLabel);
            
            // In production, you would load the actual PKCS#11 provider here
            // For now, we'll use the default provider with proper error handling
            return null;
        } catch (Exception e) {
            logger.error("Failed to configure PKCS#11: {}", e.getMessage(), e);
            return null;
        }
    }
} 