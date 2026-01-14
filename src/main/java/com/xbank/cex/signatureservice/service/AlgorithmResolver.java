package com.xbank.cex.signatureservice.service;

/**
 * Cryptographic algorithm resolver for keypair generation and signatures.
 * Provides a deterministic mapping from curve/key-type to JCA algorithm names.
 */
public final class AlgorithmResolver {
    private AlgorithmResolver() {}

    /**
     * Resolve JCA KeyPairGenerator algorithm name based on curve or key type.
     * - EC curves (secp256r1, secp384r1, secp521r1, prime256v1) -> "EC"
     * - EdDSA (ed25519, ed448) -> "Ed25519" / "Ed448"
     * - RSA family -> "RSA"
     */
    public static String resolveKeyPairAlgorithm(String curveOrType) {
        if (curveOrType == null) {
            return "EC";
        }
        String c = curveOrType.trim().toLowerCase();

        // EC family
        if (c.startsWith("secp") || c.equals("prime256v1") || c.startsWith("ec:")) {
            return "EC";
        }

        // EdDSA family
        if (c.equals("ed25519") || c.equals("edwards25519") || c.equals("ed448") || c.equals("edwards448")) {
            // Prefer Ed25519/Ed448 exact names if supported by JCA
            return c.contains("448") ? "Ed448" : "Ed25519";
        }

        // RSA family
        if (c.startsWith("rsa") || c.contains("rsa:")) {
            return "RSA";
        }

        // Default to EC
        return "EC";
    }

}


