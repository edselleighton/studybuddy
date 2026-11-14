package com.studyapp.security;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.util.Base64;

import javax.crypto.SecretKey;
import javax.crypto.spec.SecretKeySpec;

import org.junit.jupiter.api.Test;

class CredentialCipherTest {

    private static final SecretKey KEY = key((byte) 1);
    private static final SecretKey OTHER_KEY = key((byte) 2);

    private static SecretKey key(byte fill) {
        byte[] raw = new byte[32];
        java.util.Arrays.fill(raw, fill);
        return new SecretKeySpec(raw, "AES");
    }

    private static void assertRoundTrip(String username, String password) throws Exception {
        String token = CredentialCipher.encrypt(KEY, username, password);
        SavedLogin login = CredentialCipher.decrypt(KEY, token);
        assertEquals(username, login.username());
        assertEquals(password, login.password());
    }

    @Test
    void roundTripsAsciiNonAsciiAndLongValues() throws Exception {
        assertRoundTrip("studybuddy", "p@ss w0rd'\"\\;--");
        assertRoundTrip("usuario_ñ", "contraseña-密码-пароль-🔑");
        assertRoundTrip("u".repeat(32), "x".repeat(4000));
        assertRoundTrip("user", "");
    }

    @Test
    void tokenHasVersionPrefixAndHidesThePlainText() throws Exception {
        String token = CredentialCipher.encrypt(KEY, "studybuddy", "Secret-Value-123");
        assertTrue(token.startsWith("v1:"));
        assertFalse(token.contains("studybuddy"));
        assertFalse(token.contains("Secret-Value-123"));

        byte[] raw = Base64.getDecoder().decode(token.substring(3));
        String rawText = new String(raw, StandardCharsets.ISO_8859_1);
        assertFalse(rawText.contains("studybuddy"));
        assertFalse(rawText.contains("Secret-Value-123"));
    }

    @Test
    void sameInputGivesDifferentTokens() throws Exception {
        String first = CredentialCipher.encrypt(KEY, "user", "password");
        String second = CredentialCipher.encrypt(KEY, "user", "password");
        assertNotEquals(first, second, "A fresh IV must be used for every encryption");
    }

    @Test
    void wrongKeyIsRejected() throws Exception {
        String token = CredentialCipher.encrypt(KEY, "user", "password");
        assertThrows(GeneralSecurityException.class, () -> CredentialCipher.decrypt(OTHER_KEY, token));
    }

    @Test
    void everyFlippedByteIsRejected() throws Exception {
        String token = CredentialCipher.encrypt(KEY, "user", "password");
        byte[] raw = Base64.getDecoder().decode(token.substring(3));
        for (int i = 0; i < raw.length; i++) {
            byte[] changed = raw.clone();
            changed[i] ^= 0x01;
            String tampered = "v1:" + Base64.getEncoder().encodeToString(changed);
            assertThrows(GeneralSecurityException.class,
                    () -> CredentialCipher.decrypt(KEY, tampered), "byte " + i);
        }
    }

    @Test
    void truncatedTokenIsRejected() throws Exception {
        String token = CredentialCipher.encrypt(KEY, "user", "password");
        byte[] raw = Base64.getDecoder().decode(token.substring(3));
        for (int length : new int[] {0, 1, 12, 27, raw.length - 1}) {
            String shortened = "v1:" + Base64.getEncoder().encodeToString(java.util.Arrays.copyOf(raw, length));
            assertThrows(GeneralSecurityException.class,
                    () -> CredentialCipher.decrypt(KEY, shortened), "length " + length);
        }
    }

    @Test
    void malformedTokensFailCleanly() {
        assertThrows(GeneralSecurityException.class, () -> CredentialCipher.decrypt(KEY, null));
        assertThrows(GeneralSecurityException.class, () -> CredentialCipher.decrypt(KEY, ""));
        assertThrows(GeneralSecurityException.class, () -> CredentialCipher.decrypt(KEY, "v1:"));
        assertThrows(GeneralSecurityException.class, () -> CredentialCipher.decrypt(KEY, "v1:not base64!!"));
        assertThrows(GeneralSecurityException.class, () -> CredentialCipher.decrypt(KEY, "plain-text-password"));
    }

    @Test
    void unknownVersionIsRejected() throws Exception {
        String token = CredentialCipher.encrypt(KEY, "user", "password");
        String futureVersion = "v2:" + token.substring(3);
        assertThrows(GeneralSecurityException.class, () -> CredentialCipher.decrypt(KEY, futureVersion));
    }
}
