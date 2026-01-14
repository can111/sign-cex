package com.xbank.cex.signatureservice.model;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;

public class KeyGenerationRequest {

    @NotBlank(message = "Curve parameter is required")
    @Pattern(regexp = "^(secp256r1|secp384r1|secp521r1)$",
             message = "Curve must be one of: secp256r1, secp384r1, secp521r1")
    private String curve;

    // Optional for CEX profile: if not provided, service will generate an internal alias
    @Pattern(regexp = "^[A-Za-z0-9._:-]+$",
             message = "Key label may contain only A-Za-z0-9 . _ : -")
    private String keyLabel;

    public KeyGenerationRequest() {}

    public KeyGenerationRequest(String curve, String keyLabel) {
        this.curve = curve;
        this.keyLabel = keyLabel;
    }

    public String getCurve() { return curve; }
    public void setCurve(String curve) { this.curve = curve; }

    public String getKeyLabel() { return keyLabel; }
    public void setKeyLabel(String keyLabel) { this.keyLabel = keyLabel; }
}