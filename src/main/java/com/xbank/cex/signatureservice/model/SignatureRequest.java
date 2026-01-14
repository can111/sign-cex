package com.xbank.cex.signatureservice.model;

import jakarta.validation.constraints.NotBlank;

public class SignatureRequest {
    // For CEX: prefer publicKey; keyLabel kept for backward compatibility
    private String keyLabel; // optional - backward compatibility
    private String publicKey; // NEW: preferred - Base64 encoded SPKI
    private String publicKeyFingerprint; // deprecated - use publicKey instead
    
    @NotBlank(message = "Payload is required")
    private String payload;

    public SignatureRequest() {}

    public SignatureRequest(String keyLabel, String payload) {
        this.keyLabel = keyLabel;
        this.payload = payload;
    }

    public String getKeyLabel() {
        return keyLabel;
    }

    public void setKeyLabel(String keyLabel) {
        this.keyLabel = keyLabel;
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
} 