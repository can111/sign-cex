package com.xbank.cex.signatureservice.service;

import java.security.KeyPair;
import java.security.PrivateKey;
import java.security.PublicKey;

/**
 * PKCS#11 Service Interface
 * 
 * This interface provides a common contract for different HSM implementations:
 * - SoftHSM for testing and development
 * - IBM CEX HSM for production
 */
public interface Pkcs11Service {
    
    /**
     * Initialize the HSM service
     * @return true if initialization successful
     */
    boolean initialize();
    
    /**
     * Generate a new key pair
     * @param curve The elliptic curve to use (e.g., "secp256r1")
     * @param keyLabel The label for the key pair
     * @return Generated key pair
     */
    KeyPair generateKeyPair(String curve, String keyLabel);
    
    /**
     * Get private key by label
     * @param keyLabel The key label
     * @param curve The curve used for the key
     * @return Private key
     */
    PrivateKey getPrivateKey(String keyLabel, String curve);
    
    /**
     * Get public key by label directly from HSM (via PKCS#11 keystore or certificate).
     * @param keyLabel The key label
     * @return Public key or null if not found
     */
    PublicKey getPublicKey(String keyLabel);
    
    /**
     * Check if HSM is available
     * @return true if HSM is available
     */
    boolean isAvailable();
    
    /**
     * Get HSM type name
     * @return HSM type (e.g., "SoftHSM", "IBM CEX HSM")
     */
    String getHsmType();
    
    /**
     * Get HSM configuration info
     * @return Configuration information
     */
    String getConfigurationInfo();
    
    /**
     * Get PKCS#11 provider name
     * @return Provider name or null if not available
     */
    String getProviderName();

    /**
     * Whether secp256k1 is supported by current HSM/provider.
     */
    boolean isSecp256k1Supported();

    /**
     * Sign the given payload using the private key identified by label.
     * Implementations may hash the payload internally or use raw ECDSA if required by the provider.
     * The returned value must be a DER-encoded ECDSA signature.
     */
    byte[] sign(String keyLabel, String curve, byte[] payload);

    /**
     * Resolve a token alias by matching the SHA-256 fingerprint of the public key (DER-encoded).
     * @param publicKeyFingerprintHex lowercase hex of SHA-256(publicKey.getEncoded())
     * @return resolved alias or null if not found
     */
    String resolveAliasByPubkeyFingerprint(String publicKeyFingerprintHex);

    /**
     * Generate and store a self-signed certificate on the token under the given alias.
     * Helps stabilize Java KeyStore alias visibility for PKCS#11.
     * @param alias target alias
     * @param keyPair key pair (private key must be token-resident)
     * @param curve curve name for signature algorithm selection
     */
    void storeSelfSignedCertificate(String alias, KeyPair keyPair, String curve);
} 