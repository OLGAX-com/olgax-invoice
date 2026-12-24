package com.logicore.olgax.auth.service;

import com.logicore.olgax.auth.entity.User;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import javax.crypto.Cipher;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.Arrays;
import java.util.Base64;

/**
 * Module 1 security and domain service for Face Recognition Service workflows, including authentication, session, organization, branch, invitation, risk, or audit behavior.
 *
 * <p>Module context: Authentication, Security, Multi-Branch, Invitations &amp; Organization Management.</p>
 *
 * @author Olgax development team
 */

@Service
public class FaceRecognitionService {

    private static final double SIMILARITY_THRESHOLD = 0.90;
    private static final int NONCE_LENGTH = 12;
    private static final int GCM_TAG_BITS = 128;
    private final byte[] encryptionKey;
    private final SecureRandom secureRandom = new SecureRandom();

    public FaceRecognitionService(@Value("${app.jwt.secret}") String secret) {
        try {
            this.encryptionKey = MessageDigest.getInstance("SHA-256")
                    .digest(("olgax-face-template:" + secret).getBytes(StandardCharsets.UTF_8));
        } catch (java.security.NoSuchAlgorithmException exception) {
            throw new IllegalStateException("SHA-256 is required to protect face templates", exception);
        }
    }

    public void enroll(User user, String embeddingBase64) {
        float[] embedding = decodeEmbedding(embeddingBase64);
        user.setFaceEmbeddingEncrypted(encrypt(embedding));
        user.setFaceEnrolled(true);
    }

    public boolean verify(User user, String embeddingBase64) {
        if (!user.isFaceEnrolled() || user.getFaceEmbeddingEncrypted() == null) {
            return false;
        }
        float[] stored = decrypt(user.getFaceEmbeddingEncrypted());
        float[] captured = decodeEmbedding(embeddingBase64);
        if (stored.length != captured.length) {
            return false;
        }
        double dotProduct = 0;
        double storedMagnitude = 0;
        double capturedMagnitude = 0;
        for (int index = 0; index < stored.length; index++) {
            dotProduct += stored[index] * captured[index];
            storedMagnitude += stored[index] * stored[index];
            capturedMagnitude += captured[index] * captured[index];
        }
        if (storedMagnitude == 0 || capturedMagnitude == 0) {
            return false;
        }
        double similarity = dotProduct / (Math.sqrt(storedMagnitude) * Math.sqrt(capturedMagnitude));
        return similarity >= SIMILARITY_THRESHOLD;
    }

    private float[] decodeEmbedding(String encoded) {
        try {
            byte[] bytes = Base64.getDecoder().decode(encoded);
            if (bytes.length < 16 * Float.BYTES
                    || bytes.length > 4096 * Float.BYTES
                    || bytes.length % Float.BYTES != 0) {
                throw new IllegalArgumentException("Face embedding has an unsupported vector size");
            }
            ByteBuffer buffer = ByteBuffer.wrap(bytes);
            float[] values = new float[bytes.length / Float.BYTES];
            for (int index = 0; index < values.length; index++) {
                float value = buffer.getFloat();
                if (!Float.isFinite(value)) {
                    throw new IllegalArgumentException("Face embedding contains an invalid value");
                }
                values[index] = value;
            }
            return values;
        } catch (IllegalArgumentException exception) {
            throw new IllegalArgumentException("Face embedding must be Base64 encoded float-vector data", exception);
        }
    }

    private String encrypt(float[] embedding) {
        try {
            ByteBuffer plain = ByteBuffer.allocate(embedding.length * Float.BYTES);
            for (float value : embedding) {
                plain.putFloat(value);
            }
            byte[] nonce = new byte[NONCE_LENGTH];
            secureRandom.nextBytes(nonce);
            Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
            cipher.init(Cipher.ENCRYPT_MODE, new SecretKeySpec(encryptionKey, "AES"),
                    new GCMParameterSpec(GCM_TAG_BITS, nonce));
            byte[] encrypted = cipher.doFinal(plain.array());
            return Base64.getEncoder().encodeToString(ByteBuffer.allocate(nonce.length + encrypted.length)
                    .put(nonce).put(encrypted).array());
        } catch (Exception exception) {
            throw new IllegalStateException("Could not encrypt face template", exception);
        }
    }

    private float[] decrypt(String encoded) {
        try {
            byte[] encrypted = Base64.getDecoder().decode(encoded);
            if (encrypted.length <= NONCE_LENGTH + GCM_TAG_BITS / Byte.SIZE) {
                throw new IllegalArgumentException("Stored face template is invalid");
            }
            byte[] nonce = Arrays.copyOfRange(encrypted, 0, NONCE_LENGTH);
            byte[] payload = Arrays.copyOfRange(encrypted, NONCE_LENGTH, encrypted.length);
            Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
            cipher.init(Cipher.DECRYPT_MODE, new SecretKeySpec(encryptionKey, "AES"),
                    new GCMParameterSpec(GCM_TAG_BITS, nonce));
            byte[] plain = cipher.doFinal(payload);
            if (plain.length % Float.BYTES != 0) {
                throw new IllegalArgumentException("Stored face template is invalid");
            }
            ByteBuffer buffer = ByteBuffer.wrap(plain);
            float[] values = new float[plain.length / Float.BYTES];
            for (int index = 0; index < values.length; index++) {
                values[index] = buffer.getFloat();
            }
            return values;
        } catch (Exception exception) {
            throw new IllegalStateException("Could not decrypt stored face template", exception);
        }
    }
}
