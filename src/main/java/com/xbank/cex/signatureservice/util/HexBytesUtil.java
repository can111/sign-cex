package com.xbank.cex.signatureservice.util;

import java.security.MessageDigest;
import java.security.PublicKey;

public final class HexBytesUtil {
    private HexBytesUtil() {}

    public static byte[] sha256(byte[] input) {
        try {
            return MessageDigest.getInstance("SHA-256").digest(input);
        } catch (Exception e) {
            throw new RuntimeException(e);
        }
    }

    public static String sha256Hex(byte[] input) {
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            return java.util.HexFormat.of().formatHex(md.digest(input));
        } catch (Exception e) {
            return "<sha256-failed:" + e.getClass().getSimpleName() + ">";
        }
    }

    public static String toHexColon(byte[] bytes, int length) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < length && i < bytes.length; i++) {
            sb.append(String.format("%02X", bytes[i]));
            if (i + 1 < length) sb.append(':');
        }
        return sb.toString();
    }

    public static String fingerprintHex(PublicKey publicKey) {
        try {
            byte[] spki = publicKey.getEncoded();
            byte[] digest = MessageDigest.getInstance("SHA-256").digest(spki);
            return java.util.HexFormat.of().formatHex(digest).toLowerCase();
        } catch (Exception e) {
            return null;
        }
    }
}


