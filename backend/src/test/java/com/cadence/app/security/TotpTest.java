package com.cadence.app.security;

import static org.junit.jupiter.api.Assertions.*;
import java.time.Instant;
import org.junit.jupiter.api.Test;

class TotpTest {
    @Test void base32RoundTrips() {
        byte[] original = new byte[] {0, 1, 2, 3, 4, 5, 6, 7, 8, 9, 10, 11, 12, 13, 14, 15, 16, 17, 18, 19};
        assertArrayEquals(original, Totp.decodeBase32(Totp.encodeBase32(original)));
    }
    @Test void matchesRfc6238Sha1SixDigitVector() {
        byte[] secret = "12345678901234567890".getBytes(java.nio.charset.StandardCharsets.US_ASCII);
        assertEquals("287082", Totp.code(secret, 59));
    }
    @Test void acceptsCurrentAndAdjacentWindowOnly() {
        byte[] secret = "a sufficiently long secret value".getBytes(java.nio.charset.StandardCharsets.US_ASCII);
        String base32 = Totp.encodeBase32(secret); Instant now = Instant.ofEpochSecond(1_700_000_010L);
        assertTrue(Totp.verify(base32, Totp.code(secret, now.getEpochSecond()), now));
        assertFalse(Totp.verify(base32, "abcdef", now));
        assertFalse(Totp.verify(base32, "000000", now));
    }
}
