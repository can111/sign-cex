package com.xbank.cex.signatureservice.util;

import lombok.extern.slf4j.Slf4j;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.*;
import java.security.spec.ECGenParameterSpec;

/**
 * Utility class for PKCS#11 key generation operations.
 */
@Slf4j
public final class Pkcs11KeyGenerationUtil {
    private Pkcs11KeyGenerationUtil() {}

    public static class KeyIdentifiers {
        public final String ckaIdHexColon;
        public final String ckaIdHexNoColon;
        
        public KeyIdentifiers(String ckaIdHexColon, String ckaIdHexNoColon) {
            this.ckaIdHexColon = ckaIdHexColon;
            this.ckaIdHexNoColon = ckaIdHexNoColon;
        }
    }

    public static void ensureSessionForKeyGeneration(Provider provider, char[] pin) {
        try {
            KeyStore ks = Pkcs11SessionUtil.openPkcs11KeyStore(provider, pin);
            ks.size(); // Trigger login
        } catch (Exception e) {
            log.debug("[PKCS11] Explicit login attempt failed: {}", e.getMessage());
        }
    }

    public static String validateAndNormalizeCurve(String curveRaw, boolean secp256k1Supported) {
        String curve = CryptoAlgoUtil.normalizeCurve(curveRaw);
        
        if (curve != null && curve.equalsIgnoreCase("secp256k1") && !secp256k1Supported) {
            throw new UnsupportedOperationException(
                    "secp256k1 is not supported by this HSM/provider");
        }
        return curve;
    }

    public static KeyIdentifiers generateKeyIdentifiers(String keyLabel) {
        byte[] id = HexBytesUtil.sha256(keyLabel.getBytes(StandardCharsets.UTF_8));
        String ckaIdHexColon = HexBytesUtil.toHexColon(id, 16);
        String ckaIdHexNoColon = java.util.HexFormat.of()
                .formatHex(java.util.Arrays.copyOf(id, 16))
                .toLowerCase();
        
        return new KeyIdentifiers(ckaIdHexColon, ckaIdHexNoColon);
    }

    public static boolean isSoftHsmLibrary(String lib) {
        String libLower = lib != null ? lib.toLowerCase() : "";
        return libLower.contains("softhsm");
    }

    public static Path createKeyGenConfig(String lib, String slot, String keyLabel, 
                                          String ckaIdHexColon, boolean isEp11,
                                          String providerLogicalName) throws Exception {
        String tmpName = (providerLogicalName != null ? providerLogicalName : "p11") 
                + "-gen-" + System.nanoTime();
        
        String cfgText = Pkcs11ConfigUtil.buildGenCfg(tmpName, lib, slot, keyLabel, ckaIdHexColon, isEp11);
        Path cfgFile = Pkcs11ConfigUtil.writeTempConfig(cfgText);
        
        logKeyGenConfig(cfgFile, cfgText);
        return cfgFile;
    }

    public static void logKeyGenConfig(Path cfgFile, String cfgText) {
        try {
            String cfgSha = HexBytesUtil.sha256Hex(cfgText.getBytes(StandardCharsets.UTF_8));
            log.info("[PKCS11 GEN] Temp provider config at {} (sha256={})", cfgFile, cfgSha);
            
            try (java.util.stream.Stream<String> lines = Files.lines(cfgFile)) {
                String preview = lines.limit(100)
                        .collect(java.util.stream.Collectors.joining("\n"));
                log.info("==== PKCS11 GEN CONFIG PREVIEW (first 10 lines) ====\n{}", preview);
            }
        } catch (Exception e) {
            log.warn("[PKCS11 GEN] Failed to log config: {}", e.toString());
        }
    }

    public static Provider setupTempProvider(Path cfgFile) throws Exception {
        Provider base = Pkcs11ConfigUtil.ensureSunProvider();
        Provider temp = base.configure(cfgFile.toString());
        Security.addProvider(temp);
        return temp;
    }

    public static KeyPair generateKeyPairWithProvider(Provider provider, String curve) throws Exception {
        KeyPairGenerator kpg = KeyPairGenerator.getInstance("EC", provider);
        
        try {
            kpg.initialize(new ECGenParameterSpec(curve));
        } catch (InvalidAlgorithmParameterException ex) {
            // Try aliases (e.g., prime256v1 -> secp256r1)
            if ("prime256v1".equalsIgnoreCase(curve)) {
                kpg.initialize(new ECGenParameterSpec("secp256r1"));
            } else {
                throw ex;
            }
        }
        
        return kpg.generateKeyPair();
    }

    public static void cleanupKeyGenResources(Path cfgFile, Provider tempProvider, boolean isSoftHsm) {
        try { 
            Files.deleteIfExists(cfgFile); 
        } catch (Exception ignore) {}
        
        if (tempProvider != null && !isSoftHsm) {
            try {
                Security.removeProvider(tempProvider.getName());
            } catch (Exception ignore) {}
        }
    }
}

