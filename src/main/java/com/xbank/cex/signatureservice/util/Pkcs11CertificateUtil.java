package com.xbank.cex.signatureservice.util;

import lombok.extern.slf4j.Slf4j;
import org.bouncycastle.jce.provider.BouncyCastleProvider;

import java.math.BigInteger;
import java.security.*;
import java.security.cert.Certificate;
import java.security.spec.ECGenParameterSpec;
import java.util.Date;

/**
 * Utility class for PKCS#11 certificate operations.
 */
@Slf4j
public final class Pkcs11CertificateUtil {
    private Pkcs11CertificateUtil() {}

    public static Certificate buildSelfSignedCertificate(String alias, KeyPair keyPair, 
                                                         String sigAlg, PrivateKey privateKey,
                                                         String providerName) throws Exception {
        org.bouncycastle.asn1.x500.X500Name subject = 
                new org.bouncycastle.asn1.x500.X500Name("CN=" + alias);
        
        BigInteger serial = new BigInteger(64, new SecureRandom());
        Date notBefore = new Date(System.currentTimeMillis() - 60_000L);
        Date notAfter = new Date(System.currentTimeMillis() + 3650L * 24 * 60 * 60 * 1000); // ~10y
        
        org.bouncycastle.cert.X509v3CertificateBuilder builder =
            new org.bouncycastle.cert.jcajce.JcaX509v3CertificateBuilder(
                subject, serial, notBefore, notAfter, subject, keyPair.getPublic());

        org.bouncycastle.operator.ContentSigner signer = createContentSigner(sigAlg, privateKey, providerName);
        org.bouncycastle.cert.X509CertificateHolder holder = builder.build(signer);
        
        return new org.bouncycastle.cert.jcajce.JcaX509CertificateConverter()
                .setProvider(new BouncyCastleProvider())
                .getCertificate(holder);
    }

    public static org.bouncycastle.operator.ContentSigner createContentSigner(String sigAlg, 
                                                                              PrivateKey privateKey,
                                                                              String providerName) 
            throws Exception {
        // First try: JCA PKCS#11 bridge
        try {
            return new JcaPkcs11ContentSigner(sigAlg, providerName, privateKey);
        } catch (Throwable bridgeErr) {
            // Second try: BC JCA builder with provider
            try {
                return new org.bouncycastle.operator.jcajce.JcaContentSignerBuilder(sigAlg)
                        .setProvider(providerName)
                        .build(privateKey);
            } catch (Throwable signerErr) {
                // Last resort: software fallback
                return createSoftwareFallbackSigner(sigAlg, signerErr);
            }
        }
    }

    public static org.bouncycastle.operator.ContentSigner createSoftwareFallbackSigner(
            String sigAlg, Throwable originalError) throws Exception {
        try {
            KeyPairGenerator kpg = KeyPairGenerator.getInstance("EC");
            try {
                kpg.initialize(new ECGenParameterSpec("secp256r1"));
            } catch (Exception ignore) {
                kpg.initialize(256);
            }
            
            KeyPair tmp = kpg.generateKeyPair();
            log.warn("[PKCS11] Using software signer fallback to build self-signed certificate " +
                    "(signature may not verify against token key)");
            
            return new org.bouncycastle.operator.jcajce.JcaContentSignerBuilder(sigAlg)
                    .build(tmp.getPrivate());
        } catch (Exception fatal) {
            if (originalError instanceof Exception) {
                throw (Exception) originalError;
            }
            throw new Exception("ContentSigner creation failed", originalError);
        }
    }

    public static void storeCertificateInKeyStore(KeyStore keyStore, String alias, 
                                                   PrivateKey privateKey, Certificate cert) 
            throws Exception {
        // Try setKeyEntry first (associates cert with private key)
        try {
            keyStore.setKeyEntry(alias, privateKey, null, new Certificate[] { cert });
            log.info("[PKCS11] Self-signed certificate stored under alias '{}'", alias);
        } catch (Exception setKeyErr) {
            // Fallback: store cert independently
            storeCertificateOnly(keyStore, alias, cert);
        }
    }

    public static void storeCertificateOnly(KeyStore keyStore, String alias, Certificate cert) 
            throws Exception {
        try {
            keyStore.setCertificateEntry(alias, cert);
            log.info("[PKCS11] Stored certificate under alias '{}' via setCertificateEntry (fallback)", 
                    alias);
        } catch (Exception certOnlyErr) {
            throw certOnlyErr;
        }
    }

    public static void persistKeyStore(KeyStore keyStore, char[] pin) {
        try {
            keyStore.store(null, (pin != null && pin.length == 0) ? new char[0] : pin);
        } catch (Exception storeErr) {
            log.warn("[PKCS11] KeyStore.store() failed or not required: {}", storeErr.toString());
        }
    }

    public static PrivateKey extractPrivateKeyFromAlias(KeyStore keyStore, String alias, char[] pin) {
        try {
            Key k = keyStore.getKey(alias, pin);
            return (k instanceof PrivateKey) ? (PrivateKey) k : null;
        } catch (Exception e) {
            return null;
        }
    }

    public static boolean keyMatchesPublicKey(PrivateKey candidate, PublicKey targetPublicKey, 
                                              String curve, String providerName) {
        byte[] probe = new byte[] { 0x43, 0x45, 0x58, 0x2D, 0x50, 0x52, 0x4F, 0x42, 0x45 }; // "CEX-PROBE"
        
        // Try standard signature algorithm first
        if (tryStandardSignatureVerification(candidate, targetPublicKey, curve, providerName, probe)) {
            return true;
        }
        
        // Fallback to pre-hash + NONEwithECDSA
        return tryPreHashSignatureVerification(candidate, targetPublicKey, curve, providerName, probe);
    }

    public static boolean tryStandardSignatureVerification(PrivateKey candidate, PublicKey targetPublicKey, 
                                                           String curve, String providerName, byte[] probe) {
        try {
            String sigAlg = CryptoAlgoUtil.resolveSignatureAlgorithmByCurve(curve);
            
            Signature s = Signature.getInstance(sigAlg, providerName);
            s.initSign(candidate);
            s.update(probe);
            byte[] sig = s.sign();

            Signature v = Signature.getInstance(sigAlg);
            v.initVerify(targetPublicKey);
            v.update(probe);
            
            return v.verify(sig);
        } catch (Exception e) {
            return false;
        }
    }

    public static boolean tryPreHashSignatureVerification(PrivateKey candidate, PublicKey targetPublicKey, 
                                                          String curve, String providerName, byte[] probe) {
        try {
            String digestAlg = CryptoAlgoUtil.resolveDigestAlgorithmByCurve(curve);
            String sigAlg = CryptoAlgoUtil.resolveSignatureAlgorithmByCurve(curve);
            
            byte[] digest = MessageDigest.getInstance(digestAlg).digest(probe);
            
            Signature raw = Signature.getInstance("NONEwithECDSA", providerName);
            raw.initSign(candidate);
            raw.update(digest);
            byte[] sig = raw.sign();

            Signature v = Signature.getInstance(sigAlg);
            v.initVerify(targetPublicKey);
            v.update(probe);
            
            return v.verify(sig);
        } catch (Exception e) {
            return false;
        }
    }
}

