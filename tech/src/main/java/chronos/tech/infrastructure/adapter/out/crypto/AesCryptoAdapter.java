package chronos.tech.infrastructure.adapter.out.crypto;

import chronos.tech.application.port.out.CryptoPort;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import javax.crypto.Cipher;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.Arrays;
import java.util.Base64;

@Component
public class AesCryptoAdapter implements CryptoPort {
    private static final String ALGORITHM = "AES";
    private static final String GCM_TRANSFORMATION = "AES/GCM/NoPadding";
    private static final String LEGACY_TRANSFORMATION = "AES/ECB/PKCS5Padding";
    private static final String VERSION_PREFIX = "v2:";
    private static final int NONCE_LENGTH_BYTES = 12;
    private static final int TAG_LENGTH_BITS = 128;
    private static final SecureRandom SECURE_RANDOM = new SecureRandom();

    @Value("${crypto.encryption.key}")
    private String encryptionKey;

    @Value("${crypto.encryption.mode:GCM}")
    private String encryptionMode;

    @Override
    public String encrypt(String plainText) {
        if (plainText == null || plainText.isEmpty()) {
            throw new IllegalArgumentException("Texto a criptografar não pode estar vazio.");
        }

        try {
            byte[] nonce = new byte[NONCE_LENGTH_BYTES];
            SECURE_RANDOM.nextBytes(nonce);

            Cipher cipher = newGcmCipher(Cipher.ENCRYPT_MODE, nonce);
            byte[] ciphertext = cipher.doFinal(plainText.getBytes(StandardCharsets.UTF_8));
            byte[] payload = new byte[nonce.length + ciphertext.length];
            System.arraycopy(nonce, 0, payload, 0, nonce.length);
            System.arraycopy(ciphertext, 0, payload, nonce.length, ciphertext.length);

            return VERSION_PREFIX + Base64.getEncoder().encodeToString(payload);
        } catch (Exception e) {
            throw new IllegalStateException("Não foi possível criptografar a biometria.", e);
        }
    }

    @Override
    public String decrypt(String encryptedText) {
        if (encryptedText == null || encryptedText.isEmpty()) {
            throw new IllegalArgumentException("Texto a descriptografar não pode estar vazio.");
        }

        try {
            if (encryptedText.startsWith(VERSION_PREFIX)) {
                return decryptGcm(encryptedText.substring(VERSION_PREFIX.length()));
            }
            return decryptLegacy(encryptedText);
        } catch (Exception e) {
            throw new IllegalStateException("Não foi possível descriptografar a biometria.", e);
        }
    }

    @Override
    public boolean needsReencryption(String encryptedText) {
        return encryptedText != null && !encryptedText.startsWith(VERSION_PREFIX);
    }

    private String decryptGcm(String encodedPayload) throws Exception {
        byte[] payload = Base64.getDecoder().decode(encodedPayload);
        if (payload.length <= NONCE_LENGTH_BYTES + TAG_LENGTH_BITS / Byte.SIZE) {
            throw new IllegalArgumentException("Conteúdo criptografado inválido.");
        }

        byte[] nonce = Arrays.copyOfRange(payload, 0, NONCE_LENGTH_BYTES);
        byte[] ciphertext = Arrays.copyOfRange(payload, NONCE_LENGTH_BYTES, payload.length);
        Cipher cipher = newGcmCipher(Cipher.DECRYPT_MODE, nonce);
        return new String(cipher.doFinal(ciphertext), StandardCharsets.UTF_8);
    }

    /** Lê valores antigos em AES/ECB; toda nova gravação usa GCM. */
    private String decryptLegacy(String encryptedText) throws Exception {
        Cipher cipher = Cipher.getInstance(LEGACY_TRANSFORMATION);
        cipher.init(Cipher.DECRYPT_MODE, getSecretKey());
        byte[] plaintext = cipher.doFinal(Base64.getDecoder().decode(encryptedText));
        return new String(plaintext, StandardCharsets.UTF_8);
    }

    private Cipher newGcmCipher(int operation, byte[] nonce) throws Exception {
        if (!"GCM".equalsIgnoreCase(encryptionMode)) {
            throw new IllegalStateException("O modo de criptografia configurado deve ser GCM.");
        }
        Cipher cipher = Cipher.getInstance(GCM_TRANSFORMATION);
        cipher.init(operation, getSecretKey(), new GCMParameterSpec(TAG_LENGTH_BITS, nonce));
        return cipher;
    }

    private SecretKeySpec getSecretKey() throws Exception {
        byte[] keyBytes = MessageDigest.getInstance("SHA-256")
                .digest(encryptionKey.getBytes(StandardCharsets.UTF_8));
        return new SecretKeySpec(keyBytes, ALGORITHM);
    }
}
