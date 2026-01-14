package com.xbank.cex.signatureservice.util;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.Provider;

public final class Pkcs11ConfigUtil {
    private Pkcs11ConfigUtil() {}

    public static String buildProviderConfigText(String lib, String slot, String name) {
        String slotLine;
        boolean usingSlotId = (slot != null && slot.matches("^\\d{6,}$"));
        if (usingSlotId) {
            slotLine = "slot=" + slot + "\n"; // Slot ID
        } else {
            String idx = (slot == null || slot.isBlank()) ? "0" : slot;
            slotLine = "slotListIndex=" + idx + "\n"; // Index
        }
        
        // CRITICAL: Check for EP11/OpenCryptoki - they don't support attribute templates in main provider config
        String libLower = lib != null ? lib.toLowerCase() : "";
        boolean isEp11 = libLower.contains("ep11") || libLower.contains("opencryptoki");
        
        String attributes;
        if (isEp11) {
            // EP11/OpenCryptoki: bazı sürümlerde attributes(...) blokları parser hatasına neden olabiliyor.
            // Bu nedenle EP11 için attribute template'leri hiç eklemiyoruz; provider varsayılanları kullanılır.
            attributes = "";
        } else {
            // SoftHSM: set stricter defaults
            attributes =
                "attributes = compatibility\n" +
                "attributes(generate,CKO_PRIVATE_KEY,*) = { CKA_SIGN = true CKA_EXTRACTABLE = false CKA_SENSITIVE = true CKA_TOKEN = true }\n" +
                "attributes(generate,CKO_PUBLIC_KEY,*) = { CKA_VERIFY = true CKA_TOKEN = true }\n";
        }

        String threadingLine = "allowSingleThreadedModules=true\n";
        return "name=" + name + "\n" +
               "library=" + lib + "\n" +
               slotLine +
               threadingLine +
               attributes;
    }

    /**
     * NOTE: This method is legacy and not currently used since we now use the main provider
     * for key generation (see AbstractPkcs11Service.generateKeyPairWithTempProvider).
     * Kept for potential future use or fallback scenarios.
     */
    public static String buildGenCfg(String providerName, String libPath, String slotIndex,
                                     String label, String ckaIdHex, boolean ep11) {
        String slotLine = (slotIndex != null && slotIndex.matches("^\\d{6,}$"))
                ? "slot=" + slotIndex + "\n"
                : "slotListIndex=" + ((slotIndex == null || slotIndex.isBlank()) ? "0" : slotIndex) + "\n";

        // NOTE: For EP11, 'attributes = compatibility' might cause issues, but we include
        // specific attribute templates below for key generation
        String common =
                "name=" + providerName + "\n" +
                "library=" + libPath + "\n" +
                slotLine +
                "allowSingleThreadedModules=true\n" +
                "attributes = compatibility\n";

        boolean isSoftHsm = libPath != null && libPath.toLowerCase().contains("softhsm");
        String labelPartSoft = isSoftHsm ? " CKA_LABEL = \"" + label + "\" CKA_ID = " + ckaIdHex + " " : "";

        String privAttrs;
        String pubAttrs;
        if (ep11) {
            String privLabel = label;
            String pubLabel  = label;
            privAttrs =
                "attributes(generate,CKO_PRIVATE_KEY,*) = {\n" +
                "  CKA_SIGN = true\n" +
                "  CKA_EXTRACTABLE = false\n" +
                "  CKA_LABEL = \"" + privLabel + "\"\n" +
                "}\n";
            pubAttrs =
                "attributes(generate,CKO_PUBLIC_KEY,*) = {\n" +
                "  CKA_VERIFY = true\n" +
                "  CKA_LABEL = \"" + pubLabel + "\"\n" +
                "}\n";
        } else {
            privAttrs =
                "attributes(generate,CKO_PRIVATE_KEY,*) = { " +
                "CKA_SIGN = true " +
                "CKA_SENSITIVE = true " +
                "CKA_EXTRACTABLE = false " +
                "CKA_TOKEN = true" +
                labelPartSoft +
                "}\n";
            pubAttrs =
                "attributes(generate,CKO_PUBLIC_KEY,*) = { " +
                "CKA_VERIFY = true " +
                "CKA_TOKEN = true" +
                labelPartSoft +
                "}\n";
        }

        return common + privAttrs + pubAttrs;
    }

    public static Path writeTempConfig(String cfg) throws Exception {
        Path p = Files.createTempFile("pkcs11-", ".cfg");
        Files.writeString(p, cfg, StandardCharsets.UTF_8);
        p.toFile().deleteOnExit();
        return p;
    }

    // Alias for backward compatibility
    public static Path writeTemp(String text) throws Exception {
        return writeTempConfig(text);
    }

    public static Provider ensureSunProvider() throws Exception {
        Provider base = java.security.Security.getProvider("SunPKCS11");
        if (base != null) {
            return base;
        }
        Class<?> cls = Class.forName("sun.security.pkcs11.SunPKCS11");
        return (Provider) cls.getDeclaredConstructor().newInstance();
    }

    public static String detectSoftHsmLibraryFallback() {
        String[] candidates = new String[] {
            "/usr/lib/softhsm/libsofthsm2.so",
            "/usr/local/lib/softhsm/libsofthsm2.so",
            "/usr/lib/x86_64-linux-gnu/softhsm/libsofthsm2.so",
            "/usr/lib/aarch64-linux-gnu/softhsm/libsofthsm2.so",
            "/usr/lib64/softhsm/libsofthsm2.so"
        };
        for (String p : candidates) {
            try {
                if (new java.io.File(p).exists()) return p;
            } catch (Throwable ignore) {}
        }
        return null;
    }
}


