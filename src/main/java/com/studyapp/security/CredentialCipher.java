package com.studyapp.security;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.SecureRandom;
import java.util.Arrays;
import java.util.Base64;

import javax.crypto.Cipher;
import javax.crypto.SecretKey;
import javax.crypto.spec.GCMParameterSpec;

/**
 * Encrypts a username and password into one text token with AES-GCM.
 * No I/O happens here.
 *
 * <p>Token format (must stay readable by every later version):
 * {@code "v1:" + Base64(IV[12] || ciphertext || tag[16])}. The plaintext is
 * {@code writeUTF(username)} followed by {@code writeUTF(password)}, and the
 * associated data is {@code "studyapp/credentials/v1"}.
 */
public final class CredentialCipher {

    static final String VERSION_PREFIX = "v1:";
    private static final String TRANSFORMATION = "AES/GCM/NoPadding";
    private static final byte[] ASSOCIATED_DATA =
            "studyapp/credentials/v1".getBytes(StandardCharsets.US_ASCII);
    private static final int IV_BYTES = 12;
    private static final int TAG_BITS = 128;
    private static final int TAG_BYTES = TAG_BITS / 8;

    private static final SecureRandom RANDOM = new SecureRandom();

    private CredentialCipher() {
    }

    public static String encrypt(SecretKey key, String username, String password)
            throws GeneralSecurityException {
        byte[] plaintext = null;
        try {
            plaintext = serialize(username, password);
            byte[] iv = new byte[IV_BYTES];
            RANDOM.nextBytes(iv);

            Cipher cipher = Cipher.getInstance(TRANSFORMATION);
            cipher.init(Cipher.ENCRYPT_MODE, key, new GCMParameterSpec(TAG_BITS, iv));
            cipher.updateAAD(ASSOCIATED_DATA);
            byte[] ciphertext = cipher.doFinal(plaintext);

            byte[] out = new byte[IV_BYTES + ciphertext.length];
            System.arraycopy(iv, 0, out, 0, IV_BYTES);
            System.arraycopy(ciphertext, 0, out, IV_BYTES, ciphertext.length);
            return VERSION_PREFIX + Base64.getEncoder().encodeToString(out);
        } catch (IOException e) {
            throw new GeneralSecurityException("The sign-in details could not be encoded", e);
        } finally {
            wipe(plaintext);
        }
    }

    /**
     * @throws GeneralSecurityException if the token has an unknown version, is
     *         malformed, was changed, or was encrypted with a different key
     */
    public static SavedLogin decrypt(SecretKey key, String token) throws GeneralSecurityException {
        if (token == null || !token.startsWith(VERSION_PREFIX)) {
            throw new GeneralSecurityException("Unsupported saved sign-in format");
        }
        byte[] data;
        try {
            data = Base64.getDecoder().decode(token.substring(VERSION_PREFIX.length()));
        } catch (IllegalArgumentException e) {
            throw new GeneralSecurityException("Saved sign-in is not valid Base64", e);
        }
        if (data.length < IV_BYTES + TAG_BYTES) {
            throw new GeneralSecurityException("Saved sign-in is too short");
        }

        Cipher cipher = Cipher.getInstance(TRANSFORMATION);
        cipher.init(Cipher.DECRYPT_MODE, key, new GCMParameterSpec(TAG_BITS, data, 0, IV_BYTES));
        cipher.updateAAD(ASSOCIATED_DATA);
        byte[] plaintext = cipher.doFinal(data, IV_BYTES, data.length - IV_BYTES);
        try {
            return deserialize(plaintext);
        } catch (IOException e) {
            throw new GeneralSecurityException("Saved sign-in has an unexpected layout", e);
        } finally {
            wipe(plaintext);
        }
    }

    private static byte[] serialize(String username, String password) throws IOException {
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        try (DataOutputStream out = new DataOutputStream(bytes)) {
            out.writeUTF(username);
            out.writeUTF(password);
        }
        return bytes.toByteArray();
    }

    private static SavedLogin deserialize(byte[] plaintext) throws IOException {
        try (DataInputStream in = new DataInputStream(new ByteArrayInputStream(plaintext))) {
            String username = in.readUTF();
            String password = in.readUTF();
            if (in.available() != 0) {
                throw new IOException("Trailing data");
            }
            return new SavedLogin(username, password);
        }
    }

    private static void wipe(byte[] bytes) {
        if (bytes != null) {
            Arrays.fill(bytes, (byte) 0);
        }
    }
}
