package com.xbank.cex.signatureservice.service;

import com.xbank.cex.signatureservice.model.KeyGenerationRequest;
import com.xbank.cex.signatureservice.model.SignatureRequest;
import com.xbank.cex.signatureservice.model.SignatureResponse;
import com.xbank.cex.signatureservice.model.VerificationRequest;
import com.xbank.cex.signatureservice.model.VerificationResponse;
import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
@ActiveProfiles("test")
public class SoftHsmAcceptanceTest {

    @Autowired
    private SignatureService signatureService;

    @Autowired
    private Pkcs11Service pkcs11Service;

    @BeforeAll
    static void assumeSoftConfigured() {
        String lib = System.getProperty("pkcs11.library.path", System.getenv("PKCS11_LIBRARY_PATH"));
        Assumptions.assumeTrue(lib != null && !lib.isBlank(),
                "Skipping SoftHSM tests: PKCS11_LIBRARY_PATH not set");
    }

    @Test
    void generateSignVerify_withSecp256r1_shouldSucceed() {
        Assumptions.assumeTrue(pkcs11Service.initialize(), "SoftHSM not initialized");

        String label = "test-soft-" + System.currentTimeMillis();

        KeyGenerationRequest req = new KeyGenerationRequest();
        req.setCurve("secp256r1");
        req.setKeyLabel(label);

        signatureService.generateKey(req);

        SignatureRequest sreq = new SignatureRequest(label, "Hello SoftHSM");
        SignatureResponse sresp = signatureService.signWithVerifiableSignature(sreq);
        assertNotNull(sresp.getSignature());

        VerificationRequest vreq = new VerificationRequest(sresp.getPublicKey(), sresp.getPayload(), sresp.getSignature());
        VerificationResponse vresp = signatureService.verifySignature(vreq);
        assertTrue(vresp.isValid());
    }
}


