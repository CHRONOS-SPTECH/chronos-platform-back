package chronos.tech.infrastructure.adapter.out.crypto;

import chronos.tech.infrastructure.adapter.out.crypto.AesCryptoAdapter;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import javax.crypto.Cipher;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.Base64;

import static org.junit.jupiter.api.Assertions.*;

class AesCryptoAdapterTest {
    private static final String KEY = "test-only-biometric-secret-0123456789";
    private static final String BIOMETRY = "[0.12,0.34,0.56]";

    private AesCryptoAdapter adapter;

    @BeforeEach
    void setUp() {
        adapter = new AesCryptoAdapter();
        ReflectionTestUtils.setField(adapter, "encryptionKey", KEY);
        ReflectionTestUtils.setField(adapter, "encryptionMode", "GCM");
    }

    @Test
    void roundTripPreservaTextoEUsaFormatoVersionado() {
        String encrypted = adapter.encrypt(BIOMETRY);

        assertTrue(encrypted.startsWith("v2:"));
        assertEquals(BIOMETRY, adapter.decrypt(encrypted));
        assertFalse(adapter.needsReencryption(encrypted));
    }

    @Test
    void mesmaBiometriaGeraCifradosDiferentesPorUsarNonceAleatorio() {
        assertNotEquals(adapter.encrypt(BIOMETRY), adapter.encrypt(BIOMETRY));
    }

    @Test
    void adulteracaoDoCifradoGcmEhRejeitada() {
        byte[] payload = Base64.getDecoder().decode(adapter.encrypt(BIOMETRY).substring(3));
        payload[15] ^= 1;
        String adulterado = "v2:" + Base64.getEncoder().encodeToString(payload);

        assertThrows(IllegalStateException.class, () -> adapter.decrypt(adulterado));
    }

    @Test
    void cifraLegadaContinuaLegivelEIndicadaParaMigracao() throws Exception {
        String legacyCiphertext = encryptLegacy(BIOMETRY);

        assertEquals(BIOMETRY, adapter.decrypt(legacyCiphertext));
        assertTrue(adapter.needsReencryption(legacyCiphertext));
    }

    @Test
    void textoVazioNaoEhAceito() {
        assertThrows(IllegalArgumentException.class, () -> adapter.encrypt(""));
        assertThrows(IllegalArgumentException.class, () -> adapter.decrypt(""));
    }

    private String encryptLegacy(String plaintext) throws Exception {
        byte[] keyBytes = MessageDigest.getInstance("SHA-256").digest(KEY.getBytes(StandardCharsets.UTF_8));
        Cipher cipher = Cipher.getInstance("AES/ECB/PKCS5Padding");
        cipher.init(Cipher.ENCRYPT_MODE, new SecretKeySpec(keyBytes, "AES"));
        byte[] ciphertext = cipher.doFinal(plaintext.getBytes(StandardCharsets.UTF_8));
        return Base64.getEncoder().encodeToString(ciphertext);
    }
}
