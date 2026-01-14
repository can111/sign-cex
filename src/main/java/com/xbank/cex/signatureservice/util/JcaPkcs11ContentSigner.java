package com.xbank.cex.signatureservice.util;

public final class JcaPkcs11ContentSigner implements org.bouncycastle.operator.ContentSigner {
    private final String algorithm;
    private final java.security.Signature signature;
    private final java.io.ByteArrayOutputStream buffer = new java.io.ByteArrayOutputStream();

    public JcaPkcs11ContentSigner(String algorithm, String providerName, java.security.PrivateKey key) {
        try {
            this.algorithm = algorithm;
            this.signature = java.security.Signature.getInstance(algorithm, providerName);
            this.signature.initSign(key);
        } catch (Exception e) {
            throw new IllegalStateException("Failed to initialize PKCS#11 ContentSigner bridge: " + e.getMessage(), e);
        }
    }

    @Override
    public org.bouncycastle.asn1.x509.AlgorithmIdentifier getAlgorithmIdentifier() {
        if (algorithm.toUpperCase().contains("512")) {
            return new org.bouncycastle.asn1.x509.AlgorithmIdentifier(
                org.bouncycastle.asn1.x9.X9ObjectIdentifiers.ecdsa_with_SHA512);
        } else if (algorithm.toUpperCase().contains("384")) {
            return new org.bouncycastle.asn1.x509.AlgorithmIdentifier(
                org.bouncycastle.asn1.x9.X9ObjectIdentifiers.ecdsa_with_SHA384);
        }
        return new org.bouncycastle.asn1.x509.AlgorithmIdentifier(
            org.bouncycastle.asn1.x9.X9ObjectIdentifiers.ecdsa_with_SHA256);
    }

    @Override
    public java.io.OutputStream getOutputStream() {
        return buffer;
    }

    @Override
    public byte[] getSignature() {
        try {
            byte[] data = buffer.toByteArray();
            signature.update(data);
            return signature.sign();
        } catch (Exception e) {
            throw new IllegalStateException("Failed to produce signature via PKCS#11 bridge: " + e.getMessage(), e);
        }
    }
}


