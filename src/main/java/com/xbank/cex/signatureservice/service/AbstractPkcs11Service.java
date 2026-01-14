package com.xbank.cex.signatureservice.service;

import lombok.extern.slf4j.Slf4j;
import org.bouncycastle.jce.provider.BouncyCastleProvider;
import com.xbank.cex.signatureservice.util.*;

import static com.xbank.cex.signatureservice.util.Pkcs11KeyGenerationUtil.KeyIdentifiers;

import jakarta.annotation.PostConstruct;
import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.*;
import java.security.spec.ECGenParameterSpec;
import java.security.cert.Certificate;
import java.security.cert.X509Certificate;
import java.math.BigInteger;
import java.util.Date;
import java.util.Objects;

/**
 * PKCS#11 tabanlı imzalama servisleri için ortak abstract sınıf.
 * Java 17 uyumlu, compile-time'da sun.* bağımlılığı yoktur.
 */
@Slf4j
public abstract class AbstractPkcs11Service implements Pkcs11Service {

    protected volatile boolean initialized = false;
    protected Provider p11;
    protected volatile boolean secp256k1Supported = false;
    private static final Object GLOBAL_P11_INIT_LOCK = new Object();
    private static final java.util.concurrent.ConcurrentHashMap<String, Provider> GLOBAL_PROVIDER_CACHE = new java.util.concurrent.ConcurrentHashMap<>();
    private static final java.util.concurrent.ConcurrentHashMap<String, PrivateKey> PRIVATE_KEY_CACHE = new java.util.concurrent.ConcurrentHashMap<>();

    protected abstract String getLibraryPath();

    protected abstract String getSlotIndex();

    protected abstract String getProviderLogicalName();

    protected abstract char[] getUserPin();

    /**
     * Session/keystore hook: subclasses may override to customize per provider.
     */
    protected KeyStore openKeyStore() throws Exception {
        return Pkcs11SessionUtil.openPkcs11KeyStore(p11, getUserPin());
    }

    /**
     * Ensure a valid session is active. Subclasses may override for provider-specific flows.
     */
    protected void ensureSessionActive() {
        try {
            KeyStore ks = openKeyStore();
            try { ks.size(); } catch (Exception ignore) {}
        } catch (Exception e) {
            log.debug("[PKCS11] Session check skipped: {}", e.getMessage());
        }
    }

    /**
     * Subclasses may provide a library fallback detection (e.g., SoftHSM typical paths).
     */
    protected String detectLibraryFallback() {
        return null;
    }

    /**
     * Whether provider behaves like EP11/OpenCryptoki for config nuances.
     */
    protected boolean isEp11Provider() {
        String lib = getLibraryPath();
        String libLower = lib != null ? lib.toLowerCase() : "";
        return libLower.contains("ep11") || libLower.contains("opencryptoki");
    }

    /**
     * Spring lifecycle callback - initializes PKCS#11 provider on bean creation.
     * Called automatically by Spring after property injection.
     */
    @PostConstruct
    public void initializeOnStartup() {
        log.info("[PKCS11] @PostConstruct triggered - initializing HSM on startup");
        try {
            boolean success = initialize();
            if (!success) {
                log.error("[PKCS11] @PostConstruct initialization failed!");
            } else {
                log.info("[PKCS11] @PostConstruct initialization successful");
            }
        } catch (Exception e) {
            log.error("[PKCS11] @PostConstruct initialization error: {}", e.getMessage(), e);
        }
    }

    /**
     * Initializes the PKCS#11 provider.
     * Can be called explicitly or via @PostConstruct.
     */
    @Override
    public boolean initialize() {
        if (initialized) return true;
        
        synchronized (GLOBAL_P11_INIT_LOCK) {
            if (initialized) return true;

            Path tmpCfg = null;
            try {
                final String lib = getLibraryPath();
                final String slot = getSlotIndex();
                final String logicalName = getProviderLogicalName();
                Pkcs11ProviderUtil.logInitializationStart(lib, slot, logicalName);

                // Check cache first
                Provider cachedProvider = checkCachedProvider(lib, slot);
                if (cachedProvider != null) {
                    return finishInitializationWithProvider(cachedProvider);
                }

                // Detect and validate library path
                String effectiveLib = Pkcs11ProviderUtil.detectEffectiveLibrary(lib, detectLibraryFallback());
                if (effectiveLib == null) {
                    log.error("[PKCS11 INIT] Library not found: {}", lib);
                    return false;
                }

                // Check if provider already registered by logical name
                Provider existingProvider = Pkcs11ProviderUtil.checkExistingProvider(logicalName);
                if (existingProvider != null) {
                    return finishInitializationWithProvider(existingProvider);
                }

                // Configure and load new provider
                tmpCfg = Pkcs11ProviderUtil.createProviderConfiguration(effectiveLib, slot, logicalName);
                Provider newProvider = Pkcs11ProviderUtil.loadNewProvider(tmpCfg, logicalName);
                this.p11 = newProvider; // CRITICAL: Set provider instance
                
                Pkcs11ProviderUtil.logProviderInstances();
                establishKeyStoreSession();
                Pkcs11ProviderUtil.ensureBouncyCastleProvider();

                // Finalize
                cacheProvider(effectiveLib, slot, newProvider);
                return finalizeCapabilityProbe();
                
            } catch (Throwable e) {
                log.error("[PKCS11 INIT] Failed: {} - {}", e.getClass().getName(), e.getMessage(), e);
                return false;
            } finally {
                Pkcs11ProviderUtil.cleanupTempConfig(tmpCfg);
            }
        }
    }

    private Provider checkCachedProvider(String lib, String slot) {
        String cacheKey = lib + ":" + slot;
        Provider cachedProvider = GLOBAL_PROVIDER_CACHE.get(cacheKey);
        
        if (cachedProvider != null && Security.getProvider(cachedProvider.getName()) != null) {
            log.info("[PKCS11 INIT] Reusing globally cached provider: {}", cachedProvider.getName());
            return cachedProvider;
        }
        return null;
    }

    private boolean finishInitializationWithProvider(Provider provider) {
        this.p11 = provider;
        Pkcs11ProviderUtil.ensureBouncyCastleProvider();
        
        try {
            ensureSessionActive();
            log.info("[PKCS11 INIT] PKCS11 KeyStore session established (reused)");
        } catch (Exception e) {
            log.warn("[PKCS11 INIT] KeyStore login skipped (reused) due to: {} - continuing", 
                    e.getMessage());
        }
        
        return finalizeCapabilityProbe();
    }
    
    private boolean finalizeCapabilityProbe() {
        initialized = true;
        this.secp256k1Supported = CurveSupportProbe.supportsSecp256k1(p11);
        log.info("[PKCS11 INIT] secp256k1 support: {}", secp256k1Supported);
        
        boolean requireSecp256k1 = Boolean.parseBoolean(
                System.getenv().getOrDefault("APP_REQUIRE_SECP256K1", "false"));
        
        if (requireSecp256k1 && !secp256k1Supported) {
            throw new IllegalStateException(
                    "secp256k1 mechanism not supported by the current HSM/provider");
        }
        return true;
    }

    private void establishKeyStoreSession() {
        try {
            KeyStore ks = Pkcs11SessionUtil.openPkcs11KeyStore(p11, getUserPin());
            ks.size(); // Trigger session
            log.info("[PKCS11 INIT] PKCS11 KeyStore session established");
        } catch (Exception e) {
            log.warn("[PKCS11 INIT] KeyStore login skipped due to: {} - continuing", e.getMessage());
        }
    }

    private void cacheProvider(String effectiveLib, String slot, Provider provider) {
        String cacheKey = effectiveLib + ":" + slot;
        GLOBAL_PROVIDER_CACHE.put(cacheKey, provider);
    }


    private KeyPair generateKeyPairWithTempProvider(String curve, String keyLabel, 
                                                     KeyIdentifiers keyIds) throws Exception {
        // CRITICAL FIX: Always use main provider (this.p11) to avoid duplicate provider registration
        // for same library+slot which causes "CKR_CRYPTOKI_ALREADY_INITIALIZED" errors
        log.info("[PKCS11] Generating key pair with main provider: {}", p11.getName());
        
        KeyPair keyPair = Pkcs11KeyGenerationUtil.generateKeyPairWithProvider(this.p11, curve);
        bindCertificateToKey(keyLabel, keyPair, curve);
        
        log.info("[PKCS11] Generated key pair curve='{}', label='{}', id='{}'", 
                curve, keyLabel, keyIds.ckaIdHexNoColon);
        
        return keyPair;
    }

    private void bindCertificateToKey(String keyLabel, KeyPair keyPair, String curve) {
        try {
            storeSelfSignedCertificate(keyLabel, keyPair, curve);
        } catch (Exception e) {
            log.warn("[PKCS11] Failed to bind alias with self-signed cert: {}", e.toString());
        }
    }

    private PrivateKey resolvePrivateKeyForCert(String alias, KeyPair keyPair, String curve) {
        try {
            return getPrivateKey(alias, curve);
        } catch (Exception e) {
            // Fallback to key from generated key pair
            return keyPair.getPrivate();
        }
    }

    @Override
    public KeyPair generateKeyPair(String curveRaw, String keyLabel) {
        ensureInitialized();
        
        try {
            Pkcs11KeyGenerationUtil.ensureSessionForKeyGeneration(p11, getUserPin());
            String curve = Pkcs11KeyGenerationUtil.validateAndNormalizeCurve(curveRaw, secp256k1Supported);
            KeyIdentifiers keyIds = Pkcs11KeyGenerationUtil.generateKeyIdentifiers(keyLabel);
            
            return generateKeyPairWithTempProvider(curve, keyLabel, keyIds);
            
        } catch (Exception e) {
            throw new RuntimeException("Failed to generate key pair: " + e.getMessage(), e);
        }
    }

    @Override
    public PrivateKey getPrivateKey(String keyLabel, String curve) {
        ensureInitialized();
        try {
            // Fast path: cache
            PrivateKey cached = PRIVATE_KEY_CACHE.get(keyLabel);
            if (cached != null) {
                return cached;
            }

            KeyStore keyStore = Pkcs11SessionUtil.openPkcs11KeyStore(p11, getUserPin());
            Key key = keyStore.getKey(keyLabel, getUserPin());
            if (key instanceof PrivateKey) {
                PrivateKey pk = (PrivateKey) key;
                PRIVATE_KEY_CACHE.put(keyLabel, pk);
                return pk;
            }
            // If direct lookup failed, try to locate by associated certificate's public key
            try {
                Certificate cert = keyStore.getCertificate(keyLabel);
                if (cert != null) {
                    PrivateKey resolved = findPrivateKeyByPublicKey(keyStore, cert.getPublicKey(), curve);
                    if (resolved != null) {
                        PRIVATE_KEY_CACHE.put(keyLabel, resolved);
                        return resolved;
                    }
                }
            } catch (Exception ignore) {}

            throw new KeyStoreException("No private key found for alias: " + keyLabel);
        } catch (GeneralSecurityException e) {
            throw new RuntimeException("Failed to access private key: " + e.getMessage(), e);
        } catch (Exception e) {
            throw new RuntimeException("Unexpected error while retrieving private key: " + e.getMessage(), e);
        }
    }

    public Certificate getCertificate(String alias) throws Exception {
        ensureInitialized();
        KeyStore ks = Pkcs11SessionUtil.openPkcs11KeyStore(p11, getUserPin());
        return ks.getCertificate(alias);
    }

    @Override
    public String resolveAliasByPubkeyFingerprint(String publicKeyFingerprintHex) {
        ensureInitialized();
        if (publicKeyFingerprintHex == null || publicKeyFingerprintHex.isBlank()) return null;
        String needle = publicKeyFingerprintHex.toLowerCase();
        try {
            KeyStore ks = Pkcs11SessionUtil.openPkcs11KeyStore(p11, getUserPin());
            java.util.Enumeration<String> aliases = ks.aliases();
            while (aliases.hasMoreElements()) {
                String alias = aliases.nextElement();
                try {
                    Certificate cert = ks.getCertificate(alias);
                    if (cert == null) continue;
                    PublicKey pk = cert.getPublicKey();
                    String fpr = fingerprintHex(pk);
                    if (needle.equals(fpr)) {
                        log.info("[PKCS11] Resolved alias '{}' by public key fingerprint match", alias);
                        return alias;
                    }
                } catch (Exception ignore) {}
            }
        } catch (Exception e) {
            log.warn("[PKCS11] Failed to resolve alias by fingerprint: {}", e.toString());
        }
        return null;
    }

    @Override
    public void storeSelfSignedCertificate(String alias, KeyPair keyPair, String curve) {
        ensureInitialized();
        
        if (alias == null || alias.isBlank() || keyPair == null) {
            return;
        }
        
        try {
            String sigAlg = CryptoAlgoUtil.resolveSignatureAlgorithmByCurve(curve);
            PrivateKey privateKey = resolvePrivateKeyForCert(alias, keyPair, curve);
            
            Certificate cert = Pkcs11CertificateUtil.buildSelfSignedCertificate(
                    alias, keyPair, sigAlg, privateKey, getProviderName());
            
            KeyStore ks = Pkcs11SessionUtil.openPkcs11KeyStore(p11, getUserPin());
            Pkcs11CertificateUtil.storeCertificateInKeyStore(ks, alias, privateKey, cert);
            Pkcs11CertificateUtil.persistKeyStore(ks, getUserPin());
            
        } catch (Throwable t) {
            log.warn("[PKCS11] Failed to store self-signed certificate for alias '{}': {}", 
                    alias, t.toString());
        }
    }

    /**
     * Attempt to find a private key in the PKCS#11 KeyStore that matches the given public key
     * by performing a lightweight sign-and-verify probe.
     */
    private PrivateKey findPrivateKeyByPublicKey(KeyStore ks, PublicKey targetPublicKey, String curve) {
        try {
            java.util.Enumeration<String> aliases = ks.aliases();
            while (aliases.hasMoreElements()) {
                String alias = aliases.nextElement();
                PrivateKey candidate = Pkcs11CertificateUtil.extractPrivateKeyFromAlias(ks, alias, getUserPin());
                
                if (candidate != null && Pkcs11CertificateUtil.keyMatchesPublicKey(
                        candidate, targetPublicKey, curve, getProviderName())) {
                    return candidate;
                }
            }
        } catch (Exception ignore) {}
        return null;
    }

    protected static String fingerprintHex(PublicKey publicKey) {
        return HexBytesUtil.fingerprintHex(publicKey);
    }

    private void ensureInitialized() {
        if (!initialized) {
            boolean ok = initialize();
            if (!ok || !initialized) {
                throw new IllegalStateException("PKCS#11 service not initialized");
            }
        }
    }

    protected String getTokenLabelOptional() {
        return null;
    }

    @Override
    public boolean isAvailable() {
        return initialized && p11 != null;
    }

    @Override
    public String getHsmType() {
        return this.getClass().getSimpleName();
    }

    @Override
    public String getConfigurationInfo() {
        String providerName = (p11 != null ? p11.getName() : "<none>");
        String library = Objects.toString(getLibraryPath(), "<unknown>");
        String slot = Objects.toString(getSlotIndex(), "<unknown>");
        return String.format("provider=%s, library=%s, slot=%s, secp256k1Supported=%s",
                providerName, library, slot, secp256k1Supported);
    }

    @Override
    public String getProviderName() {
        return p11 != null ? p11.getName() : null;
    }

    @Override
    public PublicKey getPublicKey(String keyLabel) {
        ensureInitialized();
        try {
            KeyStore ks = Pkcs11SessionUtil.openPkcs11KeyStore(p11, getUserPin());
            Certificate cert = ks.getCertificate(keyLabel);
            if (cert instanceof X509Certificate) {
                return cert.getPublicKey();
            }
            return cert != null ? cert.getPublicKey() : null;
        } catch (Exception e) {
            return null;
        }
    }

    @Override
    public boolean isSecp256k1Supported() {
        return secp256k1Supported;
    }

    // Default signing implementation for PKCS#11-backed services (SoftHSM/CEX).
    @Override
    public byte[] sign(String keyLabel, String curve, byte[] payload) {
        ensureInitialized();
        try {
            Pkcs11SigningUtil.verifySessionBeforeSigning(p11, getUserPin());
            PrivateKey privateKey = getPrivateKey(keyLabel, curve);
            Pkcs11SigningUtil.validateSigningPrerequisites(privateKey, keyLabel, getProviderName());
            return Pkcs11SigningUtil.performSignOperation(privateKey, curve, payload, getProviderName());
        } catch (Exception e) {
            Pkcs11SigningUtil.handleSigningError(e);
            throw new RuntimeException("PKCS#11 sign failed: " + e.getMessage(), e);
        }
    }

}
