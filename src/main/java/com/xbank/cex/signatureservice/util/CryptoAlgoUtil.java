package com.xbank.cex.signatureservice.util;

public final class CryptoAlgoUtil {
    private CryptoAlgoUtil() {}

    public static String normalizeCurve(String curve) {
        if (curve == null || curve.isBlank()) return "prime256v1";
        String c = curve.toLowerCase();
        if (c.equals("secp256r1") || c.equals("nistp256")) return "prime256v1";
        return curve;
    }

    public static String resolveSignatureAlgorithmByCurve(String curve) {
        if (curve == null) return "SHA256withECDSA";
        String c = curve.toLowerCase();
        if (c.contains("384")) return "SHA384withECDSA";
        if (c.contains("521")) return "SHA512withECDSA";
        return "SHA256withECDSA";
    }

    public static String resolveDigestAlgorithmByCurve(String curve) {
        if (curve == null) return "SHA-256";
        String c = curve.toLowerCase();
        if (c.contains("384")) return "SHA-384";
        if (c.contains("521")) return "SHA-512";
        return "SHA-256";
    }
}


