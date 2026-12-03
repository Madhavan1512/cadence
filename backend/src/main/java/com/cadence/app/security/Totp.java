package com.cadence.app.security;

import java.nio.ByteBuffer;
import java.security.GeneralSecurityException;
import java.time.Instant;
import java.util.Arrays;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;

/** RFC 6238 TOTP (HMAC-SHA1, 30-second period, six digits). */
public final class Totp {
    private static final String BASE32 = "ABCDEFGHIJKLMNOPQRSTUVWXYZ234567";
    private Totp() {}

    public static String encodeBase32(byte[] input) {
        StringBuilder out = new StringBuilder(); int buffer = 0, bits = 0;
        for (byte b : input) {
            buffer = (buffer << 8) | (b & 0xff); bits += 8;
            while (bits >= 5) { out.append(BASE32.charAt((buffer >> (bits - 5)) & 31)); bits -= 5; }
        }
        if (bits > 0) out.append(BASE32.charAt((buffer << (5 - bits)) & 31));
        return out.toString();
    }

    public static byte[] decodeBase32(String value) {
        if (value == null || value.isBlank() || value.length() > 128) throw new IllegalArgumentException("Invalid authenticator secret.");
        String clean = value.replace("=", "").replace(" ", "").toUpperCase(java.util.Locale.ROOT);
        byte[] out = new byte[(clean.length() * 5) / 8]; int buffer = 0, bits = 0, index = 0;
        for (char c : clean.toCharArray()) {
            int n = BASE32.indexOf(c); if (n < 0) throw new IllegalArgumentException("Invalid authenticator secret.");
            buffer = (buffer << 5) | n; bits += 5;
            if (bits >= 8) { out[index++] = (byte) ((buffer >> (bits - 8)) & 0xff); bits -= 8; }
        }
        return Arrays.copyOf(out, index);
    }

    public static String code(byte[] secret, long epochSeconds) {
        try {
            long counter = Math.floorDiv(epochSeconds, 30L);
            byte[] message = ByteBuffer.allocate(8).putLong(counter).array();
            Mac mac = Mac.getInstance("HmacSHA1"); mac.init(new SecretKeySpec(secret, "HmacSHA1"));
            byte[] hash = mac.doFinal(message); int offset = hash[hash.length - 1] & 0x0f;
            int binary = ((hash[offset] & 0x7f) << 24) | ((hash[offset + 1] & 0xff) << 16)
                | ((hash[offset + 2] & 0xff) << 8) | (hash[offset + 3] & 0xff);
            return String.format(java.util.Locale.ROOT, "%06d", binary % 1_000_000);
        } catch (GeneralSecurityException e) { throw new IllegalStateException("TOTP calculation failed.", e); }
    }

    public static boolean verify(String base32Secret, String supplied, Instant now) {
        if (supplied == null || !supplied.matches("[0-9]{6}")) return false;
        byte[] secret;
        try { secret = decodeBase32(base32Secret); } catch (IllegalArgumentException e) { return false; }
        long current = now.getEpochSecond();
        // Permit one 30-second step on either side for clock drift.
        for (int drift = -1; drift <= 1; drift++) {
            if (java.security.MessageDigest.isEqual(code(secret, current + drift * 30L).getBytes(java.nio.charset.StandardCharsets.US_ASCII), supplied.getBytes(java.nio.charset.StandardCharsets.US_ASCII))) return true;
        }
        return false;
    }
}
