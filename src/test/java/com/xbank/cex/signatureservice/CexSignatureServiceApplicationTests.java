package com.xbank.cex.signatureservice;

import com.xbank.cex.signatureservice.model.KeyGenerationRequest;
import com.xbank.cex.signatureservice.model.KeyGenerationResponse;
import com.xbank.cex.signatureservice.model.SignatureRequest;
import com.xbank.cex.signatureservice.model.SignatureResponse;
import com.xbank.cex.signatureservice.model.VerificationRequest;
import com.xbank.cex.signatureservice.model.VerificationResponse;
import com.xbank.cex.signatureservice.service.SignatureService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.test.context.ActiveProfiles;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@ActiveProfiles("test")
class CexSignatureServiceApplicationTests {

    @Autowired
    private SignatureService signatureService;

    @Autowired
    private TestRestTemplate restTemplate;

    @LocalServerPort
    private int port;

    @Test
    void contextLoads() {
        assertNotNull(signatureService);
    }

    @Test
    void testHealthEndpoint() {
        String url = "http://localhost:" + port + "/api/v1/health";
        ResponseEntity<String> response = restTemplate.getForEntity(url, String.class);
        
        assertEquals(HttpStatus.OK, response.getStatusCode());
        assertTrue(response.getBody().contains("CEX Signature Service"));
    }

    @Test
    void testKeyGeneration() {
        String keyLabel = "test-key-" + System.currentTimeMillis();
        KeyGenerationRequest request = new KeyGenerationRequest("secp256r1", keyLabel);
        
        var response = signatureService.generateKey(request);
        
        assertNotNull(response);
        assertNotNull(response.getKeyLabel());
        assertNotNull(response.getPublicKey());
        assertEquals("secp256r1", response.getCurve());
        assertEquals(keyLabel, response.getKeyLabel());
    }

    @Test
    void testKeyGenerationViaApi() {
        String url = "http://localhost:" + port + "/api/v1/keys/generate";
        String keyLabel = "test-key-api-" + System.currentTimeMillis();
        KeyGenerationRequest request = new KeyGenerationRequest("secp256r1", keyLabel);

        ResponseEntity<KeyGenerationResponse> response = restTemplate.postForEntity(url, request, KeyGenerationResponse.class);

        assertEquals(HttpStatus.OK, response.getStatusCode());
        assertNotNull(response.getBody());
        assertEquals(keyLabel, response.getBody().getKeyLabel());
        assertEquals("secp256r1", response.getBody().getCurve());
    }

    @Test
    void testSignatureGeneration() {
        // First generate a key
        String keyLabel = "test-key-svc-" + System.currentTimeMillis();
        KeyGenerationRequest keyRequest = new KeyGenerationRequest("secp256r1", keyLabel);
        var keyResponse = signatureService.generateKey(keyRequest);
        
        // Then sign a payload
        String payload = java.util.Base64.getEncoder().encodeToString("test payload".getBytes());
        SignatureRequest signRequest = new SignatureRequest(keyResponse.getKeyLabel(), payload);
        
        var signResponse = signatureService.signWithVerifiableSignature(signRequest);
        
        assertNotNull(signResponse);
        assertNotNull(signResponse.getSignature());
        assertNotNull(signResponse.getPublicKey());
        assertEquals(payload, signResponse.getPayload());
    }

    @Test
    public void testSignatureVerification() {
        // Generate a key first
        String keyLabel = "test-key-verify-" + System.currentTimeMillis();
        KeyGenerationRequest keyRequest = new KeyGenerationRequest("secp256r1", keyLabel);
        KeyGenerationResponse keyResponse = signatureService.generateKey(keyRequest);
        
        // Generate a signature
        String payload = java.util.Base64.getEncoder().encodeToString("test payload".getBytes());
        SignatureRequest sigRequest = new SignatureRequest(keyResponse.getKeyLabel(), payload);
        SignatureResponse sigResponse = signatureService.signWithVerifiableSignature(sigRequest);
        
        // Verify the signature using the public key from the signature response
        VerificationRequest verifyRequest = new VerificationRequest(
            sigResponse.getPublicKey(), 
            payload, 
            sigResponse.getSignature()
        );
        VerificationResponse verifyResponse = signatureService.verifySignature(verifyRequest);
        
        assertTrue(verifyResponse.isValid(), "Signature verification should succeed");
    }

    @Test
    void testInvalidSignatureVerification() {
        // Create a verification request with invalid signature
        VerificationRequest verifyRequest = new VerificationRequest(
            "MFkwEwYHKoZIzj0CAQYIKoZIzj0DAQcDQgAEtest",
            "VGVzdCBtZXNzYWdlLg==",
            "invalid-signature"
        );
        
        var verifyResponse = signatureService.verifySignature(verifyRequest);
        
        assertNotNull(verifyResponse);
        assertFalse(verifyResponse.isValid());
    }

    @Test
    void testInvalidKeyLabel() {
        String payload = "VGVzdCBtZXNzYWdlLg==";
        SignatureRequest request = new SignatureRequest("KEY-INVALID", payload);
        
        assertThrows(IllegalArgumentException.class, () -> {
            signatureService.signWithVerifiableSignature(request);
        });
    }
}
