package com.xbank.cex.signatureservice.service;

import com.xbank.cex.signatureservice.model.*;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.security.*;
import java.nio.charset.StandardCharsets;
import java.security.spec.X509EncodedKeySpec;
import java.util.Base64;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import com.xbank.cex.signatureservice.util.JsonSorterUtil;

/**
 * Core service for cryptographic operations (key generation, signing, verification).
 * Uses HSM via PKCS#11 and caches metadata in KeyCacheService (in-memory).
 * No database dependency - all metadata cached for performance.
 */
@Service
public class SignatureService {
    private static final Logger logger = LoggerFactory.getLogger(SignatureService.class);

    @Autowired
    private Pkcs11Service pkcs11Service;

    @Autowired
    private KeyCacheService keyCacheService;

    
    @Autowired
    private JsonSorterUtil jsonSorterUtil;
    
    // Cache: publicKey (Base64) → alias mapping for performance
    private final java.util.concurrent.ConcurrentHashMap<String, String> publicKeyToAliasCache = 
        new java.util.concurrent.ConcurrentHashMap<>();

    public List<Map<String, Object>> listKeys() {
        logger.info("Starting to list all keys");
        
        try {
            // Try cache first
            List<Map<String, Object>> cached = keyCacheService.listKeyInfos();
            if (!cached.isEmpty()) {
                logger.info("Returning {} keys from cache", cached.size());
                return cached;
            }
            
            // Cache empty - fetch from HSM and populate cache
            logger.info("Cache empty - fetching keys from HSM");
            return fetchAndCacheKeysFromHsm();
        } catch (Exception e) {
            logger.error("Failed to list keys: {}", e.getMessage(), e);
            throw new RuntimeException("Failed to list keys", e);
        }
    }
    
    private List<Map<String, Object>> fetchAndCacheKeysFromHsm() {
        try {
            // Get provider name and use PKCS11 service methods
            String providerName = pkcs11Service.getProviderName();
            if (providerName == null) {
                logger.warn("PKCS11 provider not available");
                return List.of();
            }
            
            java.security.Provider p11Provider = java.security.Security.getProvider(providerName);
            if (p11Provider == null) {
                logger.warn("PKCS11 provider '{}' not found in Security", providerName);
                return List.of();
            }
            
            java.security.KeyStore ks = com.xbank.cex.signatureservice.util.Pkcs11SessionUtil
                .openPkcs11KeyStore(p11Provider, ((com.xbank.cex.signatureservice.service.AbstractPkcs11Service) pkcs11Service).getUserPin());
            
            java.util.List<Map<String, Object>> keys = new java.util.ArrayList<>();
            java.util.Enumeration<String> aliases = ks.aliases();
            
            while (aliases.hasMoreElements()) {
                String alias = aliases.nextElement();
                try {
                    java.security.cert.Certificate cert = ks.getCertificate(alias);
                    if (cert == null) continue;
                    
                    java.security.PublicKey pub = cert.getPublicKey();
                    String publicKeyBase64 = Base64.getEncoder().encodeToString(pub.getEncoded());
                    String fingerprint = fingerprintHex(pub.getEncoded());
                    String curve = "secp256r1"; // default, actual curve detection could be added
                    
                    // Cache it
                    keyCacheService.put(alias, publicKeyBase64, curve, fingerprint);
                    
                    Map<String, Object> keyInfo = new HashMap<>();
                    keyInfo.put("keyLabel", alias);
                    keyInfo.put("publicKey", publicKeyBase64);
                    keyInfo.put("curve", curve);
                    keys.add(keyInfo);
                    
                } catch (Exception e) {
                    logger.warn("Failed to process alias '{}': {}", alias, e.getMessage());
                }
            }
            
            logger.info("Fetched and cached {} keys from HSM", keys.size());
            return keys;
        } catch (Exception e) {
            logger.error("Failed to fetch keys from HSM: {}", e.getMessage(), e);
            return List.of();
        }
    }

    public KeyGenerationResponse generateKey(KeyGenerationRequest request) {
        logger.info("Starting key generation for curve: {}", request.getCurve());
        
        try {
            // Validate parameters (controller already does @Valid, but double-check here defensively)
            if (request.getCurve() == null || request.getCurve().trim().isEmpty()) {
                throw new IllegalArgumentException("Curve parameter is required");
            }

            // Determine alias: use provided label or generate internal one
            String keyLabel;
            if (request.getKeyLabel() == null || request.getKeyLabel().isBlank()) {
                // Label'da karakter sınırlamalarına takılmamak için UUID'yi kısalt
                String uuidHex = UUID.randomUUID().toString().replace("-", "");
                keyLabel = uuidHex.substring(0, 12); // short, token-friendly label
                logger.info("Generated internal key label: {}", keyLabel);
            } else {
                keyLabel = request.getKeyLabel().trim();
                logger.info("Using externally provided key label: {}", keyLabel);
            }

            // Prevent duplicates (check cache)
            if (keyCacheService.getPublicKeyBase64(keyLabel).isPresent()) {
                throw new IllegalArgumentException("Key label already exists: " + keyLabel);
            }

            // Check if PKCS#11 is available (attempt lazy init if not)
            if (!pkcs11Service.isAvailable()) {
                logger.warn("PKCS#11 service reported unavailable. Attempting initialization...");
                try {
                    boolean initOk = pkcs11Service.initialize();
                    logger.info("PKCS#11 initialization result: {}", initOk);
                } catch (Exception initErr) {
                    logger.error("PKCS#11 initialization threw error: {}", initErr.getMessage(), initErr);
                }
                if (!pkcs11Service.isAvailable()) {
                    throw new RuntimeException("HSM (PKCS#11) is not available");
                }
            }

            // Generate EC key pair using HSM
            KeyPair keyPair = pkcs11Service.generateKeyPair(request.getCurve(), keyLabel);
            if (keyPair == null) {
                throw new RuntimeException("Failed to generate key pair");
            }

            
            // Public key is returned as Base64 DER string (safe for JSON transport)
            byte[] spki = keyPair.getPublic().getEncoded();
            String publicKey = Base64.getEncoder().encodeToString(spki);
            String pubFprHex = fingerprintHex(spki);
            logger.info("Public key generated successfully, length: {}", publicKey.length());

            // Stabilize alias visibility by storing a self-signed certificate on token
            try {
                pkcs11Service.storeSelfSignedCertificate(keyLabel, keyPair, request.getCurve());
            } catch (Exception e) {
                logger.warn("Failed to store self-signed certificate on token: {}", e.toString());
            }

            // Cache key metadata for fast lookups
            keyCacheService.put(keyLabel, publicKey, request.getCurve(), pubFprHex);
            logger.info("Key metadata cached: label={}, fingerprint={}", keyLabel, pubFprHex);

            logger.info("Key generation completed successfully for label: {}", keyLabel);
            return new KeyGenerationResponse(keyLabel, publicKey, request.getCurve(), pubFprHex);
            
        } catch (IllegalArgumentException e) {
            logger.error("Invalid request parameters: {}", e.getMessage());
            throw e;
        } catch (Exception e) {
            logger.error("Key generation failed: {}", e.getMessage(), e);
            throw new RuntimeException("Key generation failed", e);
        }
    }

    public SignatureResponse signWithVerifiableSignature(SignatureRequest request) {
        logger.info("Starting signature generation (label={}, publicKey={}, fpr={})", 
                request.getKeyLabel(), 
                request.getPublicKey() != null ? "provided" : "null",
                request.getPublicKeyFingerprint());
        try {
            // Validate request parameters
            if (request.getPayload() == null || request.getPayload().trim().isEmpty()) {
                throw new IllegalArgumentException("Payload is required");
            }
            boolean hasPublicKey = request.getPublicKey() != null && !request.getPublicKey().trim().isEmpty();
            boolean hasLabel = request.getKeyLabel() != null && !request.getKeyLabel().trim().isEmpty();
            boolean hasFpr = request.getPublicKeyFingerprint() != null && !request.getPublicKeyFingerprint().trim().isEmpty();
            
            if (!hasPublicKey && !hasLabel && !hasFpr) {
                throw new IllegalArgumentException("At least one identifier required: publicKey, publicKeyFingerprint, or keyLabel");
            }

            // Priority: publicKey > publicKeyFingerprint > keyLabel
            String keyLabel;
            String publicKeyBase64;
            String curve;
            
            // PRIORITY 1: publicKey (NEW - preferred)
            if (hasPublicKey) {
                publicKeyBase64 = request.getPublicKey();
                
                // Check cache first for performance
                keyLabel = publicKeyToAliasCache.get(publicKeyBase64);
                
                if (keyLabel == null) {
                    // Calculate fingerprint from publicKey
                    byte[] spki = Base64.getDecoder().decode(publicKeyBase64);
                    String fingerprint = fingerprintHex(spki);
                    logger.debug("Calculated fingerprint from publicKey: {}", fingerprint);
                    
                    // Resolve alias by fingerprint
                    keyLabel = resolveAliasByFingerprint(fingerprint);
                    
                    // Cache for future requests
                    if (keyLabel != null) {
                        publicKeyToAliasCache.put(publicKeyBase64, keyLabel);
                        logger.debug("Cached publicKey → alias mapping");
                    }
                }
                
                if (keyLabel == null) {
                    throw new IllegalArgumentException("Public key not found in HSM");
                }
                
                // Determine curve (try DB first, fallback to default)
                curve = determineCurveForAlias(keyLabel);
                
                logger.info("Resolved alias='{}' from publicKey (cached={})", 
                        keyLabel, publicKeyToAliasCache.containsKey(publicKeyBase64));
            }
            // PRIORITY 2: publicKeyFingerprint (existing)
            else if (hasFpr) {
                keyLabel = resolveAliasByFingerprint(request.getPublicKeyFingerprint());
                
                if (keyLabel == null) {
                    throw new IllegalArgumentException("Public key fingerprint not found in HSM");
                }
                
                // Get public key for response
                PublicKey pub = pkcs11Service.getPublicKey(keyLabel);
                if (pub == null) throw new IllegalArgumentException("Key label not found: " + keyLabel);
                publicKeyBase64 = Base64.getEncoder().encodeToString(pub.getEncoded());
                curve = determineCurveForAlias(keyLabel);
                
                logger.info("Resolved alias='{}' from publicKeyFingerprint", keyLabel);
            }
            // PRIORITY 3: keyLabel (existing - legacy, for backward compatibility)
            else {
                keyLabel = request.getKeyLabel();
                
                // Try cache first
                var cachedPub = keyCacheService.getPublicKeyBase64(keyLabel);
                var cachedCurve = keyCacheService.getCurve(keyLabel);
                
                if (cachedPub.isPresent()) {
                    publicKeyBase64 = cachedPub.get();
                    curve = cachedCurve.orElse("secp256r1");
                    logger.debug("Resolved from cache: keyLabel={}", keyLabel);
                } else {
                    // Fetch from HSM
                    PublicKey pub = pkcs11Service.getPublicKey(keyLabel);
                    if (pub == null) {
                        throw new IllegalArgumentException("Key label not found: " + keyLabel);
                    }
                    publicKeyBase64 = Base64.getEncoder().encodeToString(pub.getEncoded());
                    curve = "secp256r1"; // default
                    logger.debug("Fetched from HSM: keyLabel={}", keyLabel);
                }
            }
            
            logger.info("Resolved signing key: label={}, curve={}", keyLabel, curve);

            // Prepare payload bytes (supports Base64 input for backward compatibility, but returns clear text)
            byte[] payloadBytes;
            try {
                payloadBytes = Base64.getDecoder().decode(request.getPayload());
            } catch (IllegalArgumentException e) {
                payloadBytes = request.getPayload().getBytes(StandardCharsets.UTF_8);
            }

            // Delegate signing to provider-specific service
            byte[] signatureBytes = pkcs11Service.sign(keyLabel, curve, payloadBytes);
            // Normalize to DER encoding if provider returned raw (r||s)
            if (signatureBytes != null && signatureBytes.length > 0 && signatureBytes[0] != 0x30 && (signatureBytes.length % 2 == 0)) {
                int half = signatureBytes.length / 2;
                if (half == 32 || half == 48 || half == 66) {
                    signatureBytes = convertRawEcdsaToDer(signatureBytes);
                }
            }
            String signatureBase64 = Base64.getEncoder().encodeToString(signatureBytes);
            logger.info("Signature generated successfully for key: {}", keyLabel);
            logger.debug("Signature length: {}", signatureBase64.length());
            return new SignatureResponse(signatureBase64, publicKeyBase64, request.getPayload());
        } catch (IllegalArgumentException e) {
            logger.error("Invalid request parameters: {}", e.getMessage());
            throw e;
        } catch (Exception e) {
            logger.error("Signature generation failed: {}", e.getMessage(), e);
            throw new RuntimeException("Signature generation failed", e);
        }
    }

    public SignatureResponse signJsonPayload(SignPayloadRequest request) {
        boolean hasPublicKey = request != null && request.getPublicKey() != null && !request.getPublicKey().isBlank();
        boolean hasLabel = request != null && request.getKeyLabel() != null && !request.getKeyLabel().isBlank();
        boolean hasFpr = request != null && request.getPublicKeyFingerprint() != null && !request.getPublicKeyFingerprint().isBlank();
        
        if (!hasPublicKey && !hasLabel && !hasFpr) {
            throw new IllegalArgumentException("At least one identifier required: publicKey, publicKeyFingerprint, or keyLabel");
        }
        
        String canonical = jsonSorterUtil.sortJsonKeys(request.getPayload());
        SignatureRequest signReq = new SignatureRequest(request.getKeyLabel(), canonical);
        signReq.setPublicKey(request.getPublicKey());
        signReq.setPublicKeyFingerprint(request.getPublicKeyFingerprint());
        return signWithVerifiableSignature(signReq);
    }

    public VerificationResponse verifySignature(VerificationRequest request) {
        logger.info("Starting signature verification");
        
        try {
            // Validate request parameters
            if (request.getPublicKey() == null || request.getPublicKey().trim().isEmpty()) {
                throw new IllegalArgumentException("Public key is required");
            }
            if (request.getPayload() == null || request.getPayload().trim().isEmpty()) {
                throw new IllegalArgumentException("Payload is required");
            }
            if (request.getSignature() == null || request.getSignature().trim().isEmpty()) {
                throw new IllegalArgumentException("Signature is required");
            }

            PublicKey publicKey;
            if (request.getPublicKeyFingerprint() != null && !request.getPublicKeyFingerprint().isBlank()) {
                // Resolve by fingerprint (HSM lookup)
                String resolvedAlias = pkcs11Service.resolveAliasByPubkeyFingerprint(request.getPublicKeyFingerprint());
                if (resolvedAlias == null) {
                    throw new IllegalArgumentException("Public key fingerprint not found on token");
                }
                PublicKey pk = pkcs11Service.getPublicKey(resolvedAlias);
                if (pk == null) {
                    throw new IllegalArgumentException("Resolved alias has no public key on token");
                }
                publicKey = pk;
            } else {
                // Decode public key
                byte[] publicKeyBytes = Base64.getDecoder().decode(request.getPublicKey());
                KeyFactory keyFactory = KeyFactory.getInstance("EC");
                X509EncodedKeySpec publicKeySpec = new X509EncodedKeySpec(publicKeyBytes);
                publicKey = keyFactory.generatePublic(publicKeySpec);
            }

            // Prepare payload bytes: accept Base64 or plain string
            byte[] payloadBytes;
            try {
                payloadBytes = Base64.getDecoder().decode(request.getPayload());
            } catch (IllegalArgumentException e) {
                payloadBytes = request.getPayload().getBytes(StandardCharsets.UTF_8);
            }

            // Verify signature (accept standard and URL-safe Base64; tolerate missing padding)
            String verifyAlg = resolveVerifyAlgorithmFromPublicKey(publicKey);
            Signature signature = Signature.getInstance(verifyAlg);
            signature.initVerify(publicKey);
            signature.update(payloadBytes);
            byte[] sigBytes;
            try {
                sigBytes = Base64.getDecoder().decode(request.getSignature());
            } catch (IllegalArgumentException e1) {
                String sig = request.getSignature().trim();
                int mod = sig.length() % 4;
                if (mod == 2) sig += "==";
                else if (mod == 3) sig += "=";
                try {
                    sigBytes = Base64.getUrlDecoder().decode(sig);
                } catch (IllegalArgumentException e2) {
                    throw e1;
                }
            }
            // Convert raw (r||s) signatures to DER if needed
            if ((sigBytes[0] != 0x30) && (sigBytes.length % 2 == 0)) {
                int half = sigBytes.length / 2;
                if (half == 32 || half == 48 || half == 66) {
                    sigBytes = convertRawEcdsaToDer(sigBytes);
                }
            }
            boolean isValid = signature.verify(sigBytes);

            String message = isValid ? "Signature is valid" : "Signature is invalid";
            logger.info("Signature verification completed: {}", message);

            return new VerificationResponse(isValid, message);
            
        } catch (IllegalArgumentException e) {
            logger.error("Invalid Base64 encoding: {}", e.getMessage());
            return new VerificationResponse(false, "Invalid Base64 encoding in signature or payload");
        } catch (Exception e) {
            logger.error("Signature verification failed: {}", e.getMessage(), e);
            return new VerificationResponse(false, "Signature verification failed: " + e.getMessage());
        }
    }

    private static String hexSha256(String input) {
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256").digest(input.getBytes(StandardCharsets.UTF_8));
            return java.util.HexFormat.of().formatHex(digest).toLowerCase();
        } catch (Exception e) {
            throw new RuntimeException("Failed to hash input", e);
        }
    }

    private static String fingerprintCkaIdColonHex(String input) {
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256").digest(input.getBytes(StandardCharsets.UTF_8));
            StringBuilder sb = new StringBuilder();
            for (int i = 0; i < 16; i++) {
                sb.append(String.format("%02x", digest[i]));
                if (i < 15) sb.append(":");
            }
            return sb.toString();
        } catch (Exception e) {
            throw new RuntimeException("Failed to build CKA_ID", e);
        }
    }

    private static String fingerprintHex(byte[] spki) {
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256").digest(spki);
            return java.util.HexFormat.of().formatHex(digest).toLowerCase();
        } catch (Exception e) {
            throw new RuntimeException("Failed to fingerprint public key", e);
        }
    }
    private PublicKey rebuildPublicKey(String publicKeyBase64) {
        try {
            byte[] publicKeyBytes = Base64.getDecoder().decode(publicKeyBase64);
            KeyFactory kf = KeyFactory.getInstance("EC");
            return kf.generatePublic(new X509EncodedKeySpec(publicKeyBytes));
        } catch (Exception e) {
            throw new RuntimeException("Failed to rebuild public key from Base64", e);
        }
    }

    private static String resolveVerifyAlgorithmFromPublicKey(PublicKey publicKey) {
        try {
            if (publicKey instanceof java.security.interfaces.ECPublicKey ecPk) {
                int fieldSize = ecPk.getParams().getCurve().getField().getFieldSize();
                if (fieldSize <= 256) return "SHA256withECDSA";
                if (fieldSize <= 384) return "SHA384withECDSA";
                return "SHA512withECDSA";
            }
        } catch (Exception ignore) {}
        return "SHA256withECDSA";
    }

    // Convert concatenated raw ECDSA (r||s) to DER sequence
    private static byte[] convertRawEcdsaToDer(byte[] raw) {
        int n = raw.length / 2;
        byte[] r = Arrays.copyOfRange(raw, 0, n);
        byte[] s = Arrays.copyOfRange(raw, n, raw.length);
        byte[] derR = toDerInteger(r);
        byte[] derS = toDerInteger(s);
        int seqLen = derR.length + derS.length;
        int lenBytes = (seqLen < 128) ? 1 : (seqLen <= 255 ? 2 : 3);
        int headerLen = 1 + lenBytes;
        byte[] out = new byte[headerLen + seqLen];
        out[0] = 0x30;
        if (lenBytes == 1) {
            out[1] = (byte) seqLen;
        } else if (lenBytes == 2) {
            out[1] = (byte) 0x81;
            out[2] = (byte) seqLen;
        } else {
            out[1] = (byte) 0x82;
            out[2] = (byte) ((seqLen >> 8) & 0xFF);
            out[3] = (byte) (seqLen & 0xFF);
        }
        int pos = headerLen;
        System.arraycopy(derR, 0, out, pos, derR.length); pos += derR.length;
        System.arraycopy(derS, 0, out, pos, derS.length);
        return out;
    }

    private static byte[] toDerInteger(byte[] val) {
        int i = 0;
        while (i < val.length && val[i] == 0) i++;
        byte[] trimmed = (i == 0) ? val : Arrays.copyOfRange(val, i, val.length);
        boolean needPad = (trimmed.length > 0 && (trimmed[0] & 0x80) != 0);
        int len = trimmed.length + (needPad ? 1 : 0);
        byte[] out = new byte[2 + len];
        out[0] = 0x02;
        out[1] = (byte) len;
        int pos = 2;
        if (needPad) out[pos++] = 0x00;
        System.arraycopy(trimmed, 0, out, pos, trimmed.length);
        return out;
    }
    
    /**
     * Resolve HSM alias by fingerprint using cache and PKCS11 service
     */
    private String resolveAliasByFingerprint(String fingerprint) {
        try {
            // Try cache first for performance
            var opt = keyCacheService.resolveAliasByFingerprint(fingerprint);
            if (opt.isPresent()) {
                logger.debug("Resolved alias from cache by fingerprint");
                return opt.get();
            }
            
            // Cache miss: iterate HSM to find matching key
            logger.debug("Cache miss - iterating HSM to resolve alias by fingerprint");
            return pkcs11Service.resolveAliasByPubkeyFingerprint(fingerprint);
        } catch (Exception e) {
            logger.warn("Failed to resolve alias by fingerprint: {}", e.getMessage());
            return null;
        }
    }
    
    /**
     * Determine curve for given alias from cache or fallback to default
     */
    private String determineCurveForAlias(String alias) {
        try {
            // Try cache
            var opt = keyCacheService.getCurve(alias);
            if (opt.isPresent()) {
                return opt.get();
            }
        } catch (Exception e) {
            logger.debug("Failed to determine curve from cache for alias {}: {}", alias, e.getMessage());
        }
        
        // Default fallback
        logger.debug("Curve not in cache for alias {}, using default", alias);
        return "secp256r1";
    }
}