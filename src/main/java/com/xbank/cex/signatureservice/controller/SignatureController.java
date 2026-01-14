package com.xbank.cex.signatureservice.controller;

import com.xbank.cex.signatureservice.model.KeyGenerationRequest;
import com.xbank.cex.signatureservice.model.KeyGenerationResponse;
import com.xbank.cex.signatureservice.model.SignatureRequest;
import com.xbank.cex.signatureservice.model.SignatureResponse;
import com.xbank.cex.signatureservice.model.VerificationRequest;
import com.xbank.cex.signatureservice.model.VerificationResponse;
import com.xbank.cex.signatureservice.util.JsonSorterUtil;
import com.xbank.cex.signatureservice.service.AuditLoggingService;
import com.xbank.cex.signatureservice.service.Pkcs11Service;
import com.xbank.cex.signatureservice.service.RateLimitingService;
import com.xbank.cex.signatureservice.service.SignatureService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/v1")
public class SignatureController {
    private static final Logger logger = LoggerFactory.getLogger(SignatureController.class);

    @Autowired
    private SignatureService signatureService;

    @Autowired
    private RateLimitingService rateLimitingService;

    @Autowired
    private AuditLoggingService auditLoggingService;

    @Autowired
    private Pkcs11Service pkcs11Service;

    // Sorting is handled in service

    @GetMapping("/health")
    public ResponseEntity<Map<String, Object>> health() {
        logger.debug("Health check requested");
        
        Map<String, Object> healthInfo = new HashMap<>();
        healthInfo.put("status", "UP");
        healthInfo.put("service", "CEX Signature Service");
        healthInfo.put("timestamp", LocalDateTime.now());
        healthInfo.put("version", "1.0.0");
        try {
            healthInfo.put("hsmType", pkcs11Service.getHsmType());
            healthInfo.put("isAvailable", pkcs11Service.isAvailable());
            healthInfo.put("providerName", pkcs11Service.getProviderName());
            healthInfo.put("secp256k1Supported", pkcs11Service.isSecp256k1Supported());
        } catch (Exception ignore) {
            // keep health minimal if HSM not loaded yet
        }
        
        return ResponseEntity.ok(healthInfo);
    }

    @GetMapping("/keys")
    public ResponseEntity<List<Map<String, Object>>> listKeys(HttpServletRequest httpRequest) {
        String clientId = getClientId(httpRequest);
        
        logger.info("List keys request received from client: {}", clientId);
        
        try {
            List<Map<String, Object>> keys = signatureService.listKeys();
            logger.info("List keys completed successfully for client: {}", clientId);
            return ResponseEntity.ok(keys);
        } catch (Exception e) {
            logger.error("List keys failed for client {}: {}", clientId, e.getMessage(), e);
            auditLoggingService.logError("LIST_KEYS", e.getMessage(), clientId);
            throw e;
        }
    }

    @PostMapping("/keys/generate")
    public ResponseEntity<KeyGenerationResponse> generateKey(@Valid @RequestBody KeyGenerationRequest request, 
                                                          HttpServletRequest httpRequest) {
        String clientId = getClientId(httpRequest);
        
        // Check rate limiting
        if (!rateLimitingService.isAllowed(clientId)) {
            auditLoggingService.logSecurityEvent("RATE_LIMIT_EXCEEDED", "Key generation rate limit exceeded", clientId);
            return ResponseEntity.status(HttpStatus.TOO_MANY_REQUESTS).build();
        }

        logger.info("Key generation request received for curve: {} from client: {}", request.getCurve(), clientId);
        
        try {
            rateLimitingService.recordRequest(clientId);
            
            KeyGenerationResponse response = signatureService.generateKey(request);
            
            auditLoggingService.logKeyGeneration(response.getKeyLabel(), request.getCurve(), clientId);
            
            logger.info("Key generation completed successfully for label: {}", response.getKeyLabel());
            return ResponseEntity.ok(response);
        } catch (IllegalArgumentException e) {
            logger.warn("Invalid key generation request from client {}: {}", clientId, e.getMessage());
            auditLoggingService.logError("KEY_GENERATION", e.getMessage(), clientId);
            throw e;
        } catch (Exception e) {
            logger.error("Key generation failed for client {}: {}", clientId, e.getMessage(), e);
            auditLoggingService.logError("KEY_GENERATION", e.getMessage(), clientId);
            throw e;
        }
    }

    @PostMapping(value = "/sign/string", consumes = "application/json")
    public ResponseEntity<SignatureResponse> signString(@Valid @RequestBody com.xbank.cex.signatureservice.model.SignStringRequest body,
                                                        HttpServletRequest httpRequest) {
        String clientId = getClientId(httpRequest);
        if (!rateLimitingService.isAllowed(clientId)) {
            auditLoggingService.logSecurityEvent("RATE_LIMIT_EXCEEDED", "Signature generation rate limit exceeded", clientId);
            return ResponseEntity.status(HttpStatus.TOO_MANY_REQUESTS).build();
        }
        logger.info("Signature request (string) received from client: {}", clientId);
        try {
            rateLimitingService.recordRequest(clientId);
            SignatureRequest req = new SignatureRequest(body.getKeyLabel(), body.getPayload());
            req.setPublicKey(body.getPublicKey());
            req.setPublicKeyFingerprint(body.getPublicKeyFingerprint());
            SignatureResponse response = signatureService.signWithVerifiableSignature(req);
            String identifier = body.getPublicKey() != null ? "<publicKey>" : 
                               (body.getKeyLabel() != null ? body.getKeyLabel() : "<fpr>");
            auditLoggingService.logSignatureGeneration(identifier, clientId, body.getPayload().length());
            logger.info("Signature generation completed successfully");
            return ResponseEntity.ok(response);
        } catch (IllegalArgumentException e) {
            logger.warn("Invalid signature request from client {}: {}", clientId, e.getMessage());
            auditLoggingService.logError("SIGNATURE_GENERATION", e.getMessage(), clientId);
            throw e;
        } catch (Exception e) {
            logger.error("Signature generation failed for client {}: {}", clientId, e.getMessage(), e);
            auditLoggingService.logError("SIGNATURE_GENERATION", e.getMessage(), clientId);
            throw e;
        }
    }

    @PostMapping(value = "/sign/payload", consumes = "application/json")
    public ResponseEntity<SignatureResponse> signPayload(@Valid @RequestBody com.xbank.cex.signatureservice.model.SignPayloadRequest request,
                                                         HttpServletRequest httpRequest) {
        String clientId = getClientId(httpRequest);
        if (!rateLimitingService.isAllowed(clientId)) {
            auditLoggingService.logSecurityEvent("RATE_LIMIT_EXCEEDED", "Signature generation rate limit exceeded", clientId);
            return ResponseEntity.status(HttpStatus.TOO_MANY_REQUESTS).build();
        }
        logger.info("Signature request (payload) received from client: {}", clientId);
        try {
            rateLimitingService.recordRequest(clientId);
            SignatureResponse response = signatureService.signJsonPayload(request);
            String identifier = request.getPublicKey() != null ? "<publicKey>" : 
                               (request.getKeyLabel() != null ? request.getKeyLabel() : "<fpr>");
            auditLoggingService.logSignatureGeneration(identifier, clientId, response.getPayload().length());
            logger.info("Signature generation completed successfully");
            return ResponseEntity.ok(response);
        } catch (IllegalArgumentException e) {
            logger.warn("Invalid signature request from client {}: {}", clientId, e.getMessage());
            auditLoggingService.logError("SIGNATURE_GENERATION", e.getMessage(), clientId);
            throw e;
        } catch (Exception e) {
            logger.error("Signature generation failed for client {}: {}", clientId, e.getMessage(), e);
            auditLoggingService.logError("SIGNATURE_GENERATION", e.getMessage(), clientId);
            throw e;
        }
    }

    @PostMapping("/verify")
    public ResponseEntity<VerificationResponse> verifySignature(@Valid @RequestBody VerificationRequest request, 
                                                             HttpServletRequest httpRequest) {
        String clientId = getClientId(httpRequest);
        
        // Check rate limiting
        if (!rateLimitingService.isAllowed(clientId)) {
            auditLoggingService.logSecurityEvent("RATE_LIMIT_EXCEEDED", "Signature verification rate limit exceeded", clientId);
            return ResponseEntity.status(HttpStatus.TOO_MANY_REQUESTS).build();
        }

        logger.info("Signature verification request received from client: {}", clientId);
        
        try {
            rateLimitingService.recordRequest(clientId);
            
            VerificationResponse response = signatureService.verifySignature(request);
            
            auditLoggingService.logSignatureVerification(clientId, response.isValid(), request.getPayload().length());
            
            logger.info("Signature verification completed with result: {}", response.isValid());
            return ResponseEntity.ok(response);
        } catch (IllegalArgumentException e) {
            logger.warn("Invalid verification request from client {}: {}", clientId, e.getMessage());
            auditLoggingService.logError("SIGNATURE_VERIFICATION", e.getMessage(), clientId);
            throw e;
        } catch (Exception e) {
            logger.error("Signature verification failed for client {}: {}", clientId, e.getMessage(), e);
            auditLoggingService.logError("SIGNATURE_VERIFICATION", e.getMessage(), clientId);
            throw e;
        }
    }

    @GetMapping("/hsm/status")
    public ResponseEntity<Map<String, Object>> getHsmStatus() {
        logger.info("Getting HSM status");
        
        Map<String, Object> status = new HashMap<>();
        status.put("hsmType", pkcs11Service.getHsmType());
        status.put("isAvailable", pkcs11Service.isAvailable());
        status.put("configurationInfo", pkcs11Service.getConfigurationInfo());
        status.put("providerName", pkcs11Service.getProviderName());
        
        return ResponseEntity.ok(status);
    }

    private String getClientId(HttpServletRequest request) {
        String clientId = request.getHeader("X-Client-ID");
        if (clientId == null || clientId.trim().isEmpty()) {
            clientId = request.getRemoteAddr();
        }
        return clientId;
    }
} 