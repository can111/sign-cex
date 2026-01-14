package com.xbank.cex.signatureservice.service;

import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.context.annotation.Profile;

import java.security.PrivateKey;
import java.security.KeyStore;
import com.xbank.cex.signatureservice.util.Pkcs11SessionUtil;

@Service
@Profile({"test","dev","docker"})
@RequiredArgsConstructor
public class SoftHSMService extends AbstractPkcs11Service {

    

    @Value("${pkcs11.library.path}")
    private String libraryPath;

    @Value("${pkcs11.slot}")
    private String slotIndex;

    @Value("${pkcs11.token.label}")
    private String providerName;

    @Value("${pkcs11.pin}")
    private String pin;

    @Override
    protected String getLibraryPath() {
        return libraryPath;
    }

    @Override
    protected String getSlotIndex() {
        return slotIndex;
    }

    @Override
    protected String getProviderLogicalName() {
        return providerName;
    }

    @Override
    protected char[] getUserPin() {
        return pin.toCharArray();
    }

    @Override
    protected String detectLibraryFallback() {
        return com.xbank.cex.signatureservice.util.Pkcs11ConfigUtil.detectSoftHsmLibraryFallback();
    }

    @Override
    protected boolean isEp11Provider() {
        return false;
    }

    @Override
    public byte[] sign(String keyLabel, String curve, byte[] payload) {
        try {
            if (!initialized) {
                initialize();
            }

            // Ensure SoftHSM session is active
            try {
                KeyStore ks = Pkcs11SessionUtil.openPkcs11KeyStore(p11, getUserPin());
                try { ks.size(); } catch (Exception ignore) {}
            } catch (Exception e) {
                // SoftHSM genellikle PIN ile ks.load yapınca oturumu açar; sorun varsa logla ama devam et
                org.slf4j.LoggerFactory.getLogger(SoftHSMService.class)
                        .debug("[SoftHSM] session check: {}", e.getMessage());
            }

            // Ana provider ile PKCS#11 KeyStore'dan private key'i al
            PrivateKey priv = getPrivateKey(keyLabel, curve);
            if (priv == null) {
                throw new IllegalStateException("Private key handle not found for label '" + keyLabel + "'");
            }

            return com.xbank.cex.signatureservice.util.Pkcs11SigningUtil
                    .performSignOperation(priv, curve, payload, getProviderName());
            
        } catch (Exception e) {
            com.xbank.cex.signatureservice.util.Pkcs11SigningUtil.handleSigningError(e);
            throw new RuntimeException("PKCS#11 sign failed: " + e.getMessage(), e);
        }
    }
}
