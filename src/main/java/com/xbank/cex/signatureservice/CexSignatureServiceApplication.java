package com.xbank.cex.signatureservice;

import com.xbank.cex.signatureservice.service.Pkcs11Service;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.core.env.Environment;

@SpringBootApplication
public class CexSignatureServiceApplication {
    private static final Logger logger = LoggerFactory.getLogger(CexSignatureServiceApplication.class);

    @Autowired
    private Pkcs11Service pkcs11Service;

    @Autowired
    private Environment environment;

    @Value("${app.test.mode:false}")
    private boolean testMode;

    public static void main(String[] args) {
        SpringApplication.run(CexSignatureServiceApplication.class, args);
    }

    @EventListener(ApplicationReadyEvent.class)
    public void checkHsmAvailability() {
        if (testMode) {
            logger.info("Test mode detected, skipping HSM availability check.");
            return;
        }

        logger.info("Checking HSM availability after startup...");
        
        // HSM is already initialized via @PostConstruct in AbstractPkcs11Service
        // Just verify it's available
        if (!pkcs11Service.isAvailable()) {
            logger.error("CRITICAL ERROR: HSM is not available!");
            logger.error("Application cannot start without HSM.");
            logger.error("Please ensure HSM is properly configured and running.");
            System.exit(1);
        }
        
        logger.info("✅ HSM is available and ready for use.");
        logger.info("Provider: {}", pkcs11Service.getProviderName());
        logger.info("HSM Type: {}", pkcs11Service.getHsmType());
    }

    
}
