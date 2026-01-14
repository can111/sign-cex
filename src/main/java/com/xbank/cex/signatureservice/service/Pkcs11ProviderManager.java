package com.xbank.cex.signatureservice.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.io.ByteArrayInputStream;
import java.io.File;
import java.io.InputStream;
import java.security.Provider;
import java.security.Security;
import java.util.Properties;

/**
 * PKCS#11 Provider Manager
 * 
 * Manages the loading and configuration of PKCS#11 providers
 * for both SoftHSM and IBM CEX HSM
 */
@Component
public class Pkcs11ProviderManager {
    private static final Logger logger = LoggerFactory.getLogger(Pkcs11ProviderManager.class);
    
    private Provider pkcs11Provider;
    private String providerName;
    private final Object initLock = new Object();

    /**
     * Load PKCS#11 provider
     * 
     * @param libraryPath Path to PKCS#11 library
     * @param slot PKCS#11 slot number
     * @param tokenLabel Token label
     * @param pin PIN for token
     * @return true if provider loaded successfully
     */
    public boolean loadProvider(String libraryPath, String slot, String tokenLabel, String pin) {
        synchronized (initLock) {
            try {
                if (pkcs11Provider != null) {
                    logger.info("PKCS#11 provider already loaded: {}", providerName);
                    return true;
                }

                // Reuse any already-registered PKCS#11 provider (avoids multi-thread init issues)
                Provider existing = findExistingPkcs11Provider(tokenLabel);
                if (existing != null) {
                    pkcs11Provider = existing;
                    providerName = existing.getName();
                    logger.info("Reusing existing PKCS#11 provider: {}", providerName);
                    return true;
                }

                logger.info("Loading PKCS#11 provider from: {}", libraryPath);

                // Check if library exists
                File libraryFile = new File(libraryPath);
                if (!libraryFile.exists()) {
                    logger.error("PKCS#11 library not found: {}", libraryPath);
                    return false;
                }

                // Create PKCS#11 configuration
                Properties config = new Properties();
                config.setProperty("library", libraryPath);
                config.setProperty("slot", slot);
                config.setProperty("name", "PKCS11-" + tokenLabel);

                // Load PKCS#11 provider using Java 9+ compatible approach
                try {
                    // Create configuration file for PKCS#11 provider
                    // Build SunPKCS11 config with CEX/opencryptoki friendly options
                    boolean useTokenLabel = tokenLabel != null && !tokenLabel.isBlank();
                    String slotLine;
                    if (slot != null && slot.matches("^\\d{6,}$")) {
                        // Treat as slot ID when 6+ digits
                        slotLine = "slot = " + slot + "\n";
                    } else {
                        String idx = (slot == null || slot.isBlank()) ? "0" : slot;
                        slotLine = "slotListIndex = " + idx + "\n";
                    }
                    String labelLine = useTokenLabel ? ("tokenLabel = " + tokenLabel + "\n") : "";

                    String configContent = String.format(
                        "name = %s\n" +
                        "library = %s\n" +
                        "%s" +                    // slot or slotListIndex
                        "%s" +                    // tokenLabel if provided
                        "handleStartupErrors = ignoreAll\n" +
                        "attributes = compatibility\n" +
                        "attributes(generate,CKO_PRIVATE_KEY,*) = { CKA_SIGN = true CKA_SENSITIVE = true CKA_EXTRACTABLE = false CKA_TOKEN = true }\n" +
                        "attributes(generate,CKO_PUBLIC_KEY,*)  = { CKA_VERIFY = true CKA_TOKEN = true }\n",
                        config.getProperty("name"),
                        config.getProperty("library"),
                        slotLine,
                        labelLine
                    );

                    // Write configuration to a temporary file
                    java.nio.file.Path configFile = java.nio.file.Files.createTempFile("pkcs11", ".cfg");
                    java.nio.file.Files.write(configFile, configContent.getBytes());
                    logger.info("PKCS#11 temp config file: {}", configFile);
                    logger.debug("PKCS#11 config content:\n{}", configContent);

                    try {
                        // Preferred path on modern JDKs: configure base SunPKCS11 provider
                        Provider base = Security.getProvider("SunPKCS11");
                        if (base != null) {
                            try {
                                Provider configured = base.configure(configFile.toString());
                                String name = configured.getName();
                                if (Security.getProvider(name) == null) {
                                    Security.addProvider(configured);
                                }
                                pkcs11Provider = Security.getProvider(name);
                                providerName = pkcs11Provider != null ? pkcs11Provider.getName() : name;

                                // Verify EC capability
                                try {
                                    java.security.KeyPairGenerator.getInstance("EC", pkcs11Provider);
                                    logger.info("PKCS#11 provider loaded and EC supported: {}", providerName);
                                    return true;
                                } catch (Exception e) {
                                    logger.warn("EC not available on provider {}: {}", providerName, e.getMessage());
                                    try {
                                        java.security.KeyPairGenerator.getInstance("ECDSA", pkcs11Provider);
                                        logger.info("PKCS#11 provider loaded and ECDSA supported: {}", providerName);
                                        return true;
                                    } catch (Exception e2) {
                                        logger.error("Provider {} lacks EC/ECDSA support: {}", providerName, e2.getMessage());
                                        if (providerName != null) {
                                            Security.removeProvider(providerName);
                                        }
                                        pkcs11Provider = null;
                                        providerName = null;
                                        // fall through to fallback path below
                                    }
                                }
                            } catch (Throwable t) {
                                String msg = t.getMessage() != null ? t.getMessage() : t.toString();
                                logger.debug("Base SunPKCS11 configure path failed: {}", msg);
                                if (msg.contains("CKR_CRYPTOKI_ALREADY_INITIALIZED") || msg.toLowerCase().contains("already initial")) {
                                    Provider reuse = findExistingPkcs11Provider(tokenLabel);
                                    if (reuse != null) {
                                        pkcs11Provider = reuse;
                                        providerName = reuse.getName();
                                        logger.info("Reused PKCS#11 provider after already-initialized notice: {}", providerName);
                                        return true;
                                    }
                                }
                            }
                        }

                        // Fallback: try SunPKCS11(String) constructor
                        try {
                            Class<?> sunPkcs11Class = Class.forName("sun.security.pkcs11.SunPKCS11");
                            Provider constructed = (Provider) sunPkcs11Class.getDeclaredConstructor(String.class)
                                .newInstance(configFile.toString());
                            if (constructed != null) {
                                String name = constructed.getName();
                                if (Security.getProvider(name) == null) {
                                    Security.addProvider(constructed);
                                }
                                pkcs11Provider = Security.getProvider(name);
                                providerName = pkcs11Provider != null ? pkcs11Provider.getName() : name;
                                try {
                                    java.security.KeyPairGenerator.getInstance("EC", pkcs11Provider);
                                    logger.info("PKCS#11 provider loaded via constructor and EC supported: {}", providerName);
                                    return true;
                                } catch (Exception e) {
                                    logger.warn("EC not available after constructor load on {}: {}", providerName, e.getMessage());
                                }
                            }
                        } catch (Throwable ctorErr) {
                            String msg = ctorErr.getMessage() != null ? ctorErr.getMessage() : ctorErr.toString();
                            logger.debug("SunPKCS11(String) constructor path failed: {}", msg);
                            if (msg.contains("CKR_CRYPTOKI_ALREADY_INITIALIZED") || msg.toLowerCase().contains("already initial")) {
                                Provider reuse = findExistingPkcs11Provider(tokenLabel);
                                if (reuse != null) {
                                    pkcs11Provider = reuse;
                                    providerName = reuse.getName();
                                    logger.info("Reused PKCS#11 provider after already-initialized notice (ctor path): {}", providerName);
                                    return true;
                                }
                            }
                        }

                        // Fallback: system property bootstrap
                        String originalProvider = System.getProperty("java.security.provider.1");
                        System.setProperty("java.security.provider.1", "sun.security.pkcs11.SunPKCS11 " + configFile.toString());
                        try {
                            Provider[] providers = Security.getProviders();
                            for (Provider provider : providers) {
                                if (provider.getName().contains("SunPKCS11")) {
                                    pkcs11Provider = provider;
                                    providerName = provider.getName();
                                    logger.info("PKCS#11 provider loaded via system property: {}", providerName);
                                    return true;
                                }
                            }
                        } finally {
                            if (originalProvider != null) {
                                System.setProperty("java.security.provider.1", originalProvider);
                            } else {
                                System.clearProperty("java.security.provider.1");
                            }
                        }

                        logger.error("Failed to load SunPKCS11 provider. Config file: {}", configFile);
                        return false;

                    } finally {
                        // Clean up temporary file
                        try {
                            java.nio.file.Files.deleteIfExists(configFile);
                        } catch (Exception e) {
                            logger.warn("Failed to delete temporary config file: {}", e.getMessage());
                        }
                    }

                } catch (Exception e) {
                    logger.error("Failed to load PKCS#11 provider: {}", e.getMessage(), e);
                    return false;
                }

            } catch (Exception e) {
                logger.error("Failed to load PKCS#11 provider: {}", e.getMessage(), e);
                return false;
            }
        }
    }
    
    /**
     * Get the loaded PKCS#11 provider
     * 
     * @return PKCS#11 provider or null if not loaded
     */
    public Provider getProvider() {
        return pkcs11Provider;
    }
    
    /**
     * Get the provider name
     * 
     * @return Provider name
     */
    public String getProviderName() {
        return providerName;
    }
    
    /**
     * Check if provider is loaded
     * 
     * @return true if provider is loaded
     */
    public boolean isProviderLoaded() {
        return pkcs11Provider != null;
    }
    
    /**
     * Remove PKCS#11 provider from security manager
     */
    public void removeProvider() {
        if (pkcs11Provider != null) {
            Security.removeProvider(providerName);
            pkcs11Provider = null;
            providerName = null;
            logger.info("PKCS#11 provider removed");
        }
    }

    /**
     * Find an already registered PKCS#11 provider to avoid multiple initializations.
     * This tries to match a provider created for the given token label or any existing SunPKCS11 instance.
     */
    private Provider findExistingPkcs11Provider(String tokenLabel) {
        Provider[] providers = Security.getProviders();
        String expectedName = "PKCS11-" + tokenLabel;
        for (Provider p : providers) {
            if (p.getName().equals(expectedName)) {
                return p;
            }
        }
        for (Provider p : providers) {
            if (p.getName().startsWith("SunPKCS11")) {
                return p;
            }
        }
        return null;
    }
} 