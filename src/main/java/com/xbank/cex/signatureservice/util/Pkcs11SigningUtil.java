package com.xbank.cex.signatureservice.util;

import lombok.extern.slf4j.Slf4j;

import java.security.*;

/**
 * Utility class for PKCS#11 signing operations.
 */
@Slf4j
public final class Pkcs11SigningUtil {
    private Pkcs11SigningUtil() {}

    public static void verifySessionBeforeSigning(Provider provider, char[] pin) {
        try {
            KeyStore ks = Pkcs11SessionUtil.openPkcs11KeyStore(provider, pin);
            ks.size(); // Trigger session verification
            log.info("[PKCS11 SIGN] KeyStore session verified (ks.size() ok)");
        } catch (Exception e) {
            log.warn("[PKCS11 SIGN] KeyStore session could not be verified prior to signing: {}", 
                    e.getMessage());
        }
    }

    public static void validateSigningPrerequisites(PrivateKey privateKey, String keyLabel, 
                                                    String providerName) {
        if (privateKey == null) {
            throw new IllegalStateException("Private key not found: " + keyLabel);
        }
        if (providerName == null) {
            throw new IllegalStateException("PKCS#11 provider not available");
        }
    }

    public static byte[] performSignOperation(PrivateKey privateKey, String curve, byte[] payload,
                                              String providerName) throws Exception {
        String sigAlg = CryptoAlgoUtil.resolveSignatureAlgorithmByCurve(curve);
        
        try {
            return signWithStandardAlgorithm(privateKey, sigAlg, providerName, payload);
        } catch (Exception mechEx) {
            log.warn("[PKCS11 SIGN] '{}' path failed on provider '{}': {}. Trying pre-hash + NONEwithECDSA.", 
                    sigAlg, providerName, mechEx.toString());
            return signWithPreHashFallback(privateKey, curve, providerName, payload);
        }
    }

    public static byte[] signWithStandardAlgorithm(PrivateKey privateKey, String sigAlg, 
                                                   String providerName, byte[] payload) throws Exception {
        Signature s = Signature.getInstance(sigAlg, providerName);
        s.initSign(privateKey);
        s.update(payload);
        byte[] sig = s.sign();
        
        boolean isDer = sig.length > 0 && (sig[0] & 0xFF) == 0x30;
        log.info("[PKCS11 SIGN] Performed '{}' via provider '{}'; signature format likely DER: {}", 
                sigAlg, providerName, isDer);
        
        return sig;
    }

    public static byte[] signWithPreHashFallback(PrivateKey privateKey, String curve, 
                                                 String providerName, byte[] payload) throws Exception {
        String digestAlg = CryptoAlgoUtil.resolveDigestAlgorithmByCurve(curve);
        byte[] digest = MessageDigest.getInstance(digestAlg).digest(payload);
        
        Signature raw = Signature.getInstance("NONEwithECDSA", providerName);
        raw.initSign(privateKey);
        raw.update(digest);
        byte[] sig = raw.sign();
        
        boolean isDer = sig.length > 0 && (sig[0] & 0xFF) == 0x30;
        log.info("[PKCS11 SIGN] Fallback 'NONEwithECDSA' succeeded; pre-hash='{}'; DER-encoded={}", 
                digestAlg, isDer);
        
        return sig;
    }

    public static void handleSigningError(Exception e) {
        String msg = e.getMessage();
        if (msg != null && (msg.contains("CKR_USER_NOT_LOGGED_IN") || 
                           msg.contains("CKR_SESSION_HANDLE_INVALID"))) {
            log.error("[PKCS11 SIGN] Likely login/session problem during sign: {}", msg);
        }
    }
}

