package com.xbank.cex.signatureservice.model;

import jakarta.validation.constraints.NotBlank;

public class VerificationRequest {
    
    // CEX: prefer fingerprint; publicKey kept for backward compatibility
    private String publicKey;
    private String publicKeyFingerprint;
    
    @NotBlank(message = "Payload is required")
    private String payload;
    
    @NotBlank(message = "Signature is required")
    private String signature;

    public VerificationRequest() {}

    public VerificationRequest(String publicKey, String payload, String signature) {
        this.publicKey = publicKey;
        this.payload = payload;
        this.signature = signature;
    }

    public String getPublicKey() {
        return publicKey;
    }

    public void setPublicKey(String publicKey) {
        this.publicKey = publicKey;
    }

    public String getPublicKeyFingerprint() {
        return publicKeyFingerprint;
    }

    public void setPublicKeyFingerprint(String publicKeyFingerprint) {
        this.publicKeyFingerprint = publicKeyFingerprint;
    }

    public String getPayload() {
        return payload;
    }

    public void setPayload(String payload) {
        this.payload = payload;
    }

    public String getSignature() {
        return signature;
    }

    public void setSignature(String signature) {
        this.signature = signature;
    }
} 