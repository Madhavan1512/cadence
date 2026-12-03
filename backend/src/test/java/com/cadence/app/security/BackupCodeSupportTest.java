package com.cadence.app.security;

import static org.junit.jupiter.api.Assertions.*;
import java.security.SecureRandom;
import java.util.Arrays;
import org.junit.jupiter.api.Test;

class BackupCodeSupportTest {
    @Test void generatedCodesUseUnambiguousBase32AlphabetAndExpectedLength() {
        String code = BackupCodeSupport.generate(new SecureRandom());
        assertEquals(16, code.length());
        assertTrue(BackupCodeSupport.isValid(code));
    }

    @Test void digestIsDeterministicAndPepperBound() {
        String code = "ABCDEFGH234567AB";
        byte[] pepper = new byte[32]; Arrays.fill(pepper, (byte) 7);
        byte[] other = new byte[32]; Arrays.fill(other, (byte) 8);
        assertEquals(BackupCodeSupport.digest(code, pepper), BackupCodeSupport.digest(code, pepper));
        assertNotEquals(BackupCodeSupport.digest(code, pepper), BackupCodeSupport.digest(code, other));
        assertEquals(64, BackupCodeSupport.digest(code, pepper).length());
    }

    @Test void malformedCodesAndWeakPepperAreRejected() {
        assertFalse(BackupCodeSupport.isValid("ABC-123"));
        assertFalse(BackupCodeSupport.isValid("ABCDEFGH012345AB"));
        assertThrows(IllegalArgumentException.class, () -> BackupCodeSupport.digest("ABC-123", new byte[32]));
        assertThrows(IllegalArgumentException.class, () -> BackupCodeSupport.digest("ABCDEFGH234567AB", new byte[16]));
    }
}
