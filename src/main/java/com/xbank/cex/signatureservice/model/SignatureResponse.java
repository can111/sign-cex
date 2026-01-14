package com.xbank.cex.signatureservice.model;

public class SignatureResponse {
    private String signature;
    private String publicKey;
    private String payload;

    public SignatureResponse() {}

    public SignatureResponse(String signature, String publicKey, String payload) {
        this.signature = signature;
        this.publicKey = publicKey;
        this.payload = payload;
    }

    public String getSignature() {
        return signature;
    }

    public void setSignature(String signature) {
        this.signature = signature;
    }

    public String getPublicKey() {
        return publicKey;
    }

    public void setPublicKey(String publicKey) {
        this.publicKey = publicKey;
    }

    public String getPayload() {
        return payload;
    }

    public void setPayload(String payload) {
        this.payload = payload;
    }
} 