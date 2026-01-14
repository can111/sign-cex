package com.xbank.cex.signatureservice.service;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
@ActiveProfiles("test")
public class Pkcs11ProviderManagerTest {

    @Autowired
    private Pkcs11ProviderManager providerManager;

    @Test
    public void testProviderManagerInitialization() {
        assertNotNull(providerManager);
    }

    @Test
    public void testProviderLoading() {
        // Test with non-existent library (should fail gracefully)
        boolean result = providerManager.loadProvider(
            "/non/existent/library.so",
            "0",
            "TEST_TOKEN",
            "1234"
        );
        
        assertFalse(result);
        assertFalse(providerManager.isProviderLoaded());
        assertNull(providerManager.getProviderName());
    }

    @Test
    public void testProviderRemoval() {
        // Test provider removal
        providerManager.removeProvider();
        assertFalse(providerManager.isProviderLoaded());
        assertNull(providerManager.getProviderName());
    }
} 