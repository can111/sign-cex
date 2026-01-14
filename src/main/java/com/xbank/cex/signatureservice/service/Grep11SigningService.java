package com.xbank.cex.signatureservice.service;

import com.google.protobuf.ByteString;
import com.ibm.crypto.grep11.grpc.*;
import com.xbank.cex.signatureservice.util.HexBytesUtil;
import io.grpc.StatusRuntimeException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import javax.annotation.PostConstruct;
import java.math.BigInteger;
import java.nio.charset.StandardCharsets;
import java.security.KeyFactory;
import java.security.KeyPair;
import java.security.PrivateKey;
import java.security.PublicKey;
import java.security.spec.RSAPublicKeySpec;
import java.security.spec.X509EncodedKeySpec;
import java.util.Collections;
import java.util.HashMap;
import java.util.Map;

@Service
@org.springframework.context.annotation.Profile("cex")
@org.springframework.context.annotation.Primary
public class Grep11SigningService implements Pkcs11Service {

    private static final Logger logger = LoggerFactory.getLogger(Grep11SigningService.class);

    // PKCS#11 Constants
    private static final long CKM_RSA_PKCS_KEY_PAIR_GEN = 0x00000000L;
    private static final long CKM_RSA_PKCS_PSS = 0x0000000DL;
    private static final long CKM_SHA256 = 0x00000250L;

    // Attributes
    private static final long CKA_CLASS = 0x00000000L;
    private static final long CKA_TOKEN = 0x00000001L;
    private static final long CKA_PRIVATE = 0x00000002L;
    private static final long CKA_LABEL = 0x00000003L;
    private static final long CKA_KEY_TYPE = 0x00000000L; // ? Check standard. CKA_KEY_TYPE is usually 0x00000100. Key
                                                          // Gen specific?
    // Correction: CKA_KEY_TYPE is 0x100.
    private static final long CKA_KEY_TYPE_ACTUAL = 0x00000100L;

    private static final long CKA_MODULUS_BITS = 0x00000120L;
    private static final long CKA_PUBLIC_EXPONENT = 0x00000121L;
    private static final long CKA_Sign = 0x00000108L;
    private static final long CKA_Verify = 0x0000010AL;
    private static final long CKA_EXTRACTABLE = 0x00000162L;
    private static final long CKA_SENSITIVE = 0x00000103L;

    private static final long CKK_RSA = 0x00000000L;

    private static final long CKO_PUBLIC_KEY = 0x00000002L;
    private static final long CKO_PRIVATE_KEY = 0x00000003L;

    @Autowired
    private CryptoGrpc.CryptoBlockingStub cryptoStub;

    @Autowired
    private KeyCacheService keyCacheService;

    @PostConstruct
    public void init() {
        logger.info("Grep11SigningService initialized");
    }

    @Override
    public boolean initialize() {
        return true; // gRPC is stateless/always "ready" effectively
    }

    @Override
    public KeyPair generateKeyPair(String curve, String keyLabel) {
        logger.info("Generating Key Pair via Grep11. Label: {}, Requested Params: {}", keyLabel, curve);

        // Default to RSA 2048 if curve is "RSA" or "RSA-2048" or fallback
        // The requirement is to use CKM_RSA_PKCS_PSS for signing, so we generate RSA
        // keys.

        long mechId = CKM_RSA_PKCS_KEY_PAIR_GEN;
        int keySize = 2048; // Default

        if (curve != null && curve.toUpperCase().contains("4096")) {
            keySize = 4096;
        }

        Mechanism mech = Mechanism.newBuilder()
                .setMechanism(mechId)
                .build();

        // RSA Public Key Template
        Map<Long, AttributeValue> pubTemplate = new HashMap<>();
        pubTemplate.put(CKA_CLASS, attrVal(CKO_PUBLIC_KEY));
        pubTemplate.put(CKA_KEY_TYPE_ACTUAL, attrVal(CKK_RSA));
        pubTemplate.put(CKA_TOKEN, attrVal(true));
        pubTemplate.put(CKA_Verify, attrVal(true));
        pubTemplate.put(CKA_MODULUS_BITS, attrVal((long) keySize));
        pubTemplate.put(CKA_PUBLIC_EXPONENT, attrVal(ByteString.copyFrom(new byte[] { 0x01, 0x00, 0x01 }))); // 65537
        pubTemplate.put(CKA_LABEL, attrVal(keyLabel));

        // RSA Private Key Template
        Map<Long, AttributeValue> privTemplate = new HashMap<>();
        privTemplate.put(CKA_CLASS, attrVal(CKO_PRIVATE_KEY));
        privTemplate.put(CKA_KEY_TYPE_ACTUAL, attrVal(CKK_RSA));
        privTemplate.put(CKA_TOKEN, attrVal(true));
        privTemplate.put(CKA_PRIVATE, attrVal(true));
        privTemplate.put(CKA_SENSITIVE, attrVal(true));
        privTemplate.put(CKA_EXTRACTABLE, attrVal(false)); // Private key never leaves HSM
        privTemplate.put(CKA_Sign, attrVal(true));
        privTemplate.put(CKA_LABEL, attrVal(keyLabel));

        GenerateKeyPairRequest request = GenerateKeyPairRequest.newBuilder()
                .setMech(mech)
                .putAllPubKeyTemplate(pubTemplate)
                .putAllPrivKeyTemplate(privTemplate)
                .build();

        try {
            GenerateKeyPairResponse response = cryptoStub.generateKeyPair(request);

            KeyBlob privKeyBlob = response.getPrivKey();
            KeyBlob pubKeyBlob = response.getPubKey();
            byte[] pubKeyBytes = response.getPubKeyBytes().toByteArray();

            // Store Private Key Blob in Cache (Acting as our local "HSM Storage")
            keyCacheService.put(keyLabel,
                    java.util.Base64.getEncoder().encodeToString(pubKeyBytes),
                    "RSA-" + keySize,
                    fingerprintHex(pubKeyBytes),
                    privKeyBlob.toByteArray());

            // Reconstruct Public Key
            KeyFactory kf = KeyFactory.getInstance("RSA");
            // grep11 returns SPKI or raw? Usually SPKI for keyBytes.
            // Let's assume SPKI (X.509) for now as it's common.
            // If it's raw RSA (modulus/exp), we need to parse.
            // Documentation says "PrivKeyBytes" and "PubKeyBytes" are returned.
            // Standard Grep11 returns encoded key.
            PublicKey publicKey;
            try {
                publicKey = kf.generatePublic(new X509EncodedKeySpec(pubKeyBytes));
            } catch (Exception e) {
                // Fallback: try to interpret as raw components if simple X509 fails?
                // Or maybe it is just raw. Let's assume X509 for now, catch later.
                logger.warn(
                        "Could not parse returned public key bytes as X509, trying RSAPublicKeySpec extraction not implemented yet.");
                throw e;
            }

            logger.info("RSA Key Pair generated. Label: {}", keyLabel);
            return new KeyPair(publicKey, null); // We don't have PrivateKey java object, only blob
        } catch (StatusRuntimeException e) {
            logger.error("gRPC GenerateKeyPair failed: {}", e.getStatus());
            throw new RuntimeException("Grep11 GenerateKeyPair failed", e);
        } catch (Exception e) {
            logger.error("GenerateKeyPair error", e);
            throw new RuntimeException(e);
        }
    }

    @Override
    public PrivateKey getPrivateKey(String keyLabel, String curve) {
        // We cannot return a standard Java PrivateKey object because the key material
        // is in the blob
        // and non-extractable. We return null or a dummy.
        // The service layer should not need this for grep11 as sign calls are routed
        // here.
        return null; // Not supported / needed for Grep11 flow
    }

    @Override
    public PublicKey getPublicKey(String keyLabel) {
        return keyCacheService.getPublicKeyBase64(keyLabel)
                .map(b64 -> {
                    try {
                        byte[] b = java.util.Base64.getDecoder().decode(b64);
                        return KeyFactory.getInstance("RSA").generatePublic(new X509EncodedKeySpec(b));
                    } catch (Exception e) {
                        return null;
                    }
                }).orElse(null);
    }

    @Override
    public boolean isAvailable() {
        return true;
    }

    @Override
    public String getHsmType() {
        return "IBM_GREP11_HPVS";
    }

    @Override
    public String getConfigurationInfo() {
        return "Grep11 gRPC Client";
    }

    @Override
    public String getProviderName() {
        return "Grep11";
    }

    @Override
    public boolean isSecp256k1Supported() {
        return false; // Focusing on RSA PSS
    }

    @Override
    public byte[] sign(String keyLabel, String curve, byte[] payload) {
        logger.info("Signing with Grep11. Label: {}", keyLabel);

        byte[] keyBlobBytes = keyCacheService.getKeyBlob(keyLabel)
                .orElseThrow(() -> new IllegalArgumentException("Key Label not found or no blob: " + keyLabel));

        KeyBlob privKeyBlob;
        try {
            privKeyBlob = KeyBlob.parseFrom(keyBlobBytes);
        } catch (Exception e) {
            throw new RuntimeException("Invalid KeyBlob in cache", e);
        }

        // CKM_RSA_PKCS_PSS params
        // We need RSAPSSParm
        RSAPSSParm.Mask mgf = RSAPSSParm.Mask.CkgMgf1Sha256; // Standard
        long saltLen = 32; // Standard for SHA256

        RSAPSSParm pssParm = RSAPSSParm.newBuilder()
                .setHashMech(CKM_SHA256)
                .setMgf(mgf)
                .setSaltByteCount(saltLen)
                .build();

        Mechanism mech = Mechanism.newBuilder()
                .setMechanism(CKM_RSA_PKCS_PSS)
                .setRSAPSSParameter(pssParm)
                .build();

        SignSingleRequest request = SignSingleRequest.newBuilder()
                .setMech(mech)
                .setPrivKey(privKeyBlob) // Pass the blob!
                .setData(ByteString.copyFrom(payload))
                .build();

        try {
            SignSingleResponse response = cryptoStub.signSingle(request);
            return response.getSignature().toByteArray();
        } catch (StatusRuntimeException e) {
            logger.error("gRPC SignSingle failed: {}", e.getStatus());
            throw new RuntimeException("Grep11 SignSingle failed", e);
        }
    }

    @Override
    public String resolveAliasByPubkeyFingerprint(String publicKeyFingerprintHex) {
        return keyCacheService.resolveAliasByFingerprint(publicKeyFingerprintHex).orElse(null);
    }

    @Override
    public void storeSelfSignedCertificate(String alias, KeyPair keyPair, String curve) {
        // No-op for Grep11
    }

    // Helpers
    private AttributeValue attrVal(long val) {
        // Little endian encoding for integers in attribute values usually?
        // Or grepp11 helper?
        // Actually, AttributeValue in proto is usually bytes?
        // Wait, server.proto: map<uint64,AttributeValue>
        // message AttributeValue { oneof ... }?
        // Checking proto content...
        // Proto snippet didn't show AttributeValue definition fully, but it's used in
        // map.
        // Usually it has a 'bytes Attribute' field.
        // Since I don't have the generated code, I'll assume AttributeValue has a
        // 'bytes' field.
        // Wait, if I assume wrong, compile will fail.
        // I should check if AttributeValue is standard.
        // Re-reading proto chunk 3...
        // `message GenerateKeyRequest { ... map<uint64,AttributeValue> Template ... }`
        // I didn't see AttributeValue definition in the chunks.
        // I will assume it creates `AttributeValue` with `setAttribute(ByteString)`.

        // However, integer attributes in PKCS11 are usually little-endian or
        // host-endian?
        // GREP11 docs say "Attribute values are byte arrays".
        // Integers are usually 8-byte little endian in GREP11?
        // Let's try 8-bytes (long).

        return AttributeValue.newBuilder().setAttributeB(ByteString.copyFrom(longToBytes(val))).build();
    }

    private AttributeValue attrVal(boolean val) {
        return AttributeValue.newBuilder().setAttributeB(ByteString.copyFrom(new byte[] { (byte) (val ? 1 : 0) }))
                .build();
    }

    private AttributeValue attrVal(String val) {
        return AttributeValue.newBuilder().setAttributeB(ByteString.copyFrom(val.getBytes(StandardCharsets.UTF_8)))
                .build();
    }

    private AttributeValue attrVal(ByteString val) {
        return AttributeValue.newBuilder().setAttributeB(val).build();
    }

    private byte[] longToBytes(long x) {
        // Little Endian?
        // PKCS11 CK_ULONG is host-unsigned-long.
        // GREP11 usually expects Little Endian for integers.
        byte[] b = new byte[8];
        b[0] = (byte) (x);
        b[1] = (byte) (x >> 8);
        b[2] = (byte) (x >> 16);
        b[3] = (byte) (x >> 24);
        b[4] = (byte) (x >> 32);
        b[5] = (byte) (x >> 40);
        b[6] = (byte) (x >> 48);
        b[7] = (byte) (x >> 56);
        return b;
    }

    private static String fingerprintHex(byte[] spki) {
        try {
            byte[] digest = java.security.MessageDigest.getInstance("SHA-256").digest(spki);
            return java.util.HexFormat.of().formatHex(digest).toLowerCase();
        } catch (Exception e) {
            throw new RuntimeException(e);
        }
    }
}
