package com.xbank.cex.signatureservice.util;

import java.security.KeyPairGenerator;
import java.security.Provider;
import java.security.spec.ECGenParameterSpec;

public final class CurveSupportProbe {
    private CurveSupportProbe() {}

    public static boolean supportsSecp256k1(Provider provider) {
        try {
            KeyPairGenerator kpg = KeyPairGenerator.getInstance("EC", provider);
            kpg.initialize(new ECGenParameterSpec("secp256k1"));
            return true;
        } catch (Exception e) {
            return false;
        }
    }
}


