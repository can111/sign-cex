package com.xbank.cex.signatureservice.util;

import java.security.KeyStore;
import java.security.Provider;

public final class Pkcs11SessionUtil {
    private Pkcs11SessionUtil() {}

    public static KeyStore openPkcs11KeyStore(Provider provider, char[] pin) throws Exception {
        KeyStore ks = KeyStore.getInstance("PKCS11", provider);
        if (pin != null && pin.length == 0) {
            ks.load(null, new char[0]);
        } else {
            ks.load(null, pin);
        }
        return ks;
    }
}


