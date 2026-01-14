package com.xbank.cex.signatureservice.model;

import com.fasterxml.jackson.annotation.JsonInclude;

@JsonInclude(JsonInclude.Include.NON_NULL)
public class SignPayloadRequest {
    private String keyLabel; // optional for backward compatibility
    private String publicKey; // NEW: preferred - Base64 encoded SPKI
    private String publicKeyFingerprint; // deprecated - use publicKey instead
    private Object payload;

    public SignPayloadRequest() {}

    public SignPayloadRequest(String keyLabel, Object payload) {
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

    public Object getPayload() {
        return payload;
    }

    public void setPayload(Object payload) {
        this.payload = payload;
    }
}


