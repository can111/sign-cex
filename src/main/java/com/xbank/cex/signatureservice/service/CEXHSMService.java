package com.xbank.cex.signatureservice.service;

import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.context.annotation.Profile;

@Service
@Profile("legacy-cex")
@RequiredArgsConstructor
public class CEXHSMService extends AbstractPkcs11Service {

    @Value("${hsm.library.path}")
    private String libraryPath;

    @Value("${hsm.slot.index}")
    private String slotIndex;

    @Value("${hsm.provider.name}")
    private String providerName;

    @Value("${hsm.user.pin}")
    private String pin;

    @Value("${pkcs11.token.label:}")
    private String tokenLabel;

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
    protected String getTokenLabelOptional() {
        return tokenLabel;
    }

    @Override
    protected void ensureSessionActive() {
        try {
            java.security.KeyStore ks = com.xbank.cex.signatureservice.util.Pkcs11SessionUtil.openPkcs11KeyStore(p11, getUserPin());
            try { ks.size(); } catch (Exception ignore) {}
        } catch (Exception e) {
            // CEX/OpenCryptoki bazı ortamlarda oturumu farklı yönetebilir; uyarı düş ve üst katmana bırak
            org.slf4j.LoggerFactory.getLogger(CEXHSMService.class)
                .warn("[CEX] session check failed: {}", e.getMessage());
        }
    }

    @Override
    protected boolean isEp11Provider() {
        return true;
    }

}
