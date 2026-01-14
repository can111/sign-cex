package com.xbank.cex.signatureservice.util;

import lombok.extern.slf4j.Slf4j;
import org.bouncycastle.jce.provider.BouncyCastleProvider;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.Provider;
import java.security.Security;

/**
 * Utility class for PKCS#11 provider initialization and management.
 */
@Slf4j
public final class Pkcs11ProviderUtil {
    private Pkcs11ProviderUtil() {}

    public static void logInitializationStart(String lib, String slot, String logicalName) {
        log.info("[PKCS11 INIT] lib='{}', slot='{}', providerName='{}'", lib, slot, logicalName);
        
        String libLower = lib != null ? lib.toLowerCase() : "";
        if (libLower.contains("softhsm")) {
            String softhsmConf = System.getenv().getOrDefault("SOFTHSM2_CONF", "/etc/softhsm/softhsm2.conf");
            log.info("[PKCS11 INIT] SOFTHSM2_CONF='{}' (exists? {})", 
                    softhsmConf, new File(softhsmConf).exists());
        }
    }

    public static String detectEffectiveLibrary(String lib, String fallback) {
        if (lib != null && !lib.isBlank() && new File(lib).exists()) {
            return lib;
        }
        
        if (fallback != null) {
            log.warn("[PKCS11 INIT] Provided library not found ({}). Using detected fallback: {}", 
                    lib, fallback);
            return fallback;
        }
        return null;
    }

    public static Provider checkExistingProvider(String logicalName) {
        if (logicalName == null) {
            return null;
        }
        
        Provider existing = Security.getProvider(logicalName);
        if (existing != null) {
            log.info("[PKCS11 INIT] Reusing existing provider: {}", existing.getName());
            return existing;
        }
        return null;
    }

    public static Path createProviderConfiguration(String effectiveLib, String slot, String logicalName) 
            throws Exception {
        String cfgText = Pkcs11ConfigUtil.buildProviderConfigText(effectiveLib, slot, logicalName);
        String cfgSha = calculateConfigSha256(cfgText);
        
        Path tmpCfg = Pkcs11ConfigUtil.writeTempConfig(cfgText);
        log.info("[PKCS11 INIT] Provider config file at {} (sha256={})", tmpCfg, cfgSha);
        
        logConfigPreview(tmpCfg);
        return tmpCfg;
    }

    public static String calculateConfigSha256(String cfgText) {
        return HexBytesUtil.sha256Hex(cfgText.getBytes(StandardCharsets.UTF_8));
    }

    public static void logConfigPreview(Path cfgFile) {
        try (java.util.stream.Stream<String> lines = Files.lines(cfgFile)) {
            String preview = lines.limit(10)
                .map(s -> s.replaceAll("(CKA_LABEL = \").*?(\")", "$1***$2")
                           .replaceAll("(CKA_ID = )([0-9A-Fa-f:]+)", "$1***"))
                .collect(java.util.stream.Collectors.joining("\n"));
            log.info("==== PKCS11 CONFIG PREVIEW (first 10 lines) ====\n{}", preview);
        } catch (Exception e) {
            log.warn("[PKCS11 INIT] Failed to preview PKCS11 cfg: {}", e.toString());
        }
    }

    public static Provider loadNewProvider(Path tmpCfg, String logicalName) throws Exception {
        Provider base = getSunPKCS11BaseProvider();
        
        try {
            log.info("[PKCS11 INIT] Calling SunPKCS11.configure with file={}", tmpCfg);
            Provider configured = base.configure(tmpCfg.toString());
            return registerProvider(configured);
            
        } catch (Throwable t) {
            return handleAlreadyInitializedError(t, logicalName);
        }
    }

    public static Provider getSunPKCS11BaseProvider() throws Exception {
        return Pkcs11ConfigUtil.ensureSunProvider();
    }

    public static Provider registerProvider(Provider configured) {
        String configuredName = configured.getName();
        Provider already = Security.getProvider(configuredName);
        
        if (already == null) {
            Security.addProvider(configured);
            log.info("[PKCS11 INIT] Provider loaded: {}", configured.getName());
            return configured;
        } else {
            log.info("[PKCS11 INIT] Provider already registered: {}", already.getName());
            return already;
        }
    }

    public static Provider handleAlreadyInitializedError(Throwable t, String logicalName) throws Exception {
        String msg = t.getMessage() != null ? t.getMessage() : t.toString();
        
        if (msg.contains("CKR_CRYPTOKI_ALREADY_INITIALIZED") || 
            msg.toLowerCase().contains("already initial")) {
            
            Provider reuse = (logicalName != null) ? Security.getProvider(logicalName) : null;
            if (reuse != null) {
                log.info("[PKCS11 INIT] Reused provider after 'already initialized': {}", 
                        reuse.getName());
                return reuse;
            }
        }
        
        if (t instanceof Exception) {
            throw (Exception) t;
        }
        throw new Exception("PKCS#11 provider initialization failed", t);
    }

    public static void logProviderInstances() {
        try {
            Provider[] all = Security.getProviders();
            StringBuilder sb = new StringBuilder();
            int count = 0;
            
            for (Provider pr : all) {
                if (pr.getClass().getName().equals("sun.security.pkcs11.SunPKCS11")) {
                    count++;
                    sb.append("[").append(count).append("] name=").append(pr.getName()).append("\n");
                }
            }
            
            log.info("[PKCS11 INIT] SunPKCS11 provider instances={}{}", 
                    count, count > 0 ? "\n" + sb : "");
            
            if (count > 1) {
                log.warn("[PKCS11 INIT] Multiple SunPKCS11 instances detected. " +
                        "Ensure only one instance per library/slot to avoid 'multi-thread init failed'.");
            }
        } catch (Throwable ignore) {}
    }

    public static void ensureBouncyCastleProvider() {
        if (Security.getProvider("BC") == null) {
            Security.addProvider(new BouncyCastleProvider());
            log.info("[PKCS11 INIT] BouncyCastle added");
        }
    }

    public static void cleanupTempConfig(Path tmpCfg) {
        if (tmpCfg != null) {
            try { 
                Files.deleteIfExists(tmpCfg); 
            } catch (Exception ignore) {}
        }
    }
}

