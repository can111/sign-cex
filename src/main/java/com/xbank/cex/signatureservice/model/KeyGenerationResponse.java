package com.xbank.cex.signatureservice.model;

public class KeyGenerationResponse {
    private String keyLabel; // may be null for CEX
    private String publicKey; // PRIMARY identifier - Base64 encoded SPKI
    private String curve;
    
    @Deprecated // Use publicKey instead - will be removed in v2.0
    private String publicKeyFingerprint; // hex sha256 of SPKI

    public KeyGenerationResponse() {}

    public KeyGenerationResponse(String keyLabel, String publicKey, String curve, String publicKeyFingerprint) {
        this.keyLabel = keyLabel;
        this.publicKey = publicKey;
        this.curve = curve;
        this.publicKeyFingerprint = publicKeyFingerprint;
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

    public String getCurve() {
        return curve;
    }

    public void setCurve(String curve) {
        this.curve = curve;
    }

    public String getPublicKeyFingerprint() {
        return publicKeyFingerprint;
    }

    public void setPublicKeyFingerprint(String publicKeyFingerprint) {
        this.publicKeyFingerprint = publicKeyFingerprint;
    }
} 