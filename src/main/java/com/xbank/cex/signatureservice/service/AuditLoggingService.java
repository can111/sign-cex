package com.xbank.cex.signatureservice.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.UUID;

@Service
public class AuditLoggingService {
    private static final Logger logger = LoggerFactory.getLogger(AuditLoggingService.class);

    @Value("${app.audit.logging.enabled:true}")
    private boolean auditLoggingEnabled;

    public void logKeyGeneration(String keyLabel, String curve, String clientId) {
        if (!auditLoggingEnabled) {
            return;
        }

        String auditId = UUID.randomUUID().toString();
        logger.info("AUDIT[{}] KEY_GENERATION - KeyLabel: {}, Curve: {}, ClientId: {}, Timestamp: {}", 
                   auditId, keyLabel, curve, clientId, LocalDateTime.now());
    }

    public void logSignatureGeneration(String keyLabel, String clientId, int payloadLength) {
        if (!auditLoggingEnabled) {
            return;
        }

        String auditId = UUID.randomUUID().toString();
        logger.info("AUDIT[{}] SIGNATURE_GENERATION - KeyLabel: {}, ClientId: {}, PayloadLength: {}, Timestamp: {}", 
                   auditId, keyLabel, clientId, payloadLength, LocalDateTime.now());
    }

    public void logSignatureVerification(String clientId, boolean isValid, int payloadLength) {
        if (!auditLoggingEnabled) {
            return;
        }

        String auditId = UUID.randomUUID().toString();
        logger.info("AUDIT[{}] SIGNATURE_VERIFICATION - ClientId: {}, Valid: {}, PayloadLength: {}, Timestamp: {}", 
                   auditId, clientId, isValid, payloadLength, LocalDateTime.now());
    }

    public void logSecurityEvent(String eventType, String details, String clientId) {
        if (!auditLoggingEnabled) {
            return;
        }

        String auditId = UUID.randomUUID().toString();
        logger.warn("AUDIT[{}] SECURITY_EVENT - Type: {}, Details: {}, ClientId: {}, Timestamp: {}", 
                   auditId, eventType, details, clientId, LocalDateTime.now());
    }

    public void logError(String operation, String errorMessage, String clientId) {
        if (!auditLoggingEnabled) {
            return;
        }

        String auditId = UUID.randomUUID().toString();
        logger.error("AUDIT[{}] ERROR - Operation: {}, Error: {}, ClientId: {}, Timestamp: {}", 
                   auditId, operation, errorMessage, clientId, LocalDateTime.now());
    }
} 