package com.cadence.app.security;

import java.nio.charset.StandardCharsets;
import java.security.SecureRandom;
import java.util.HexFormat;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;

/** Small, independently testable helpers for privileged-account one-time backup codes. */
public final class BackupCodeSupport {
    private BackupCodeSupport() {}

    public static String generate(SecureRandom random) {
        byte[] bytes = new byte[10];
        random.nextBytes(bytes);
        return Totp.encodeBase32(bytes);
    }

    public static boolean isValid(String code) {
        return code != null && code.matches("[A-Z2-7]{16}");
    }

    public static String digest(String code, byte[] pepper) {
        if (!isValid(code)) throw new IllegalArgumentException("Invalid backup-code format.");
        if (pepper == null || pepper.length < 32) throw new IllegalArgumentException("Backup-code pepper is not configured.");
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(pepper, "HmacSHA256"));
            return HexFormat.of().formatHex(mac.doFinal(code.getBytes(StandardCharsets.US_ASCII)));
        } catch (Exception e) {
            throw new IllegalStateException("Could not protect MFA backup code.", e);
        }
    }
}
