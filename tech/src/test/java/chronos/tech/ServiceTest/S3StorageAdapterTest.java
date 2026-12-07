package chronos.tech.ServiceTest;

import chronos.tech.infrastructure.adapter.out.storage.S3StorageAdapter;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockMultipartFile;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.S3Utilities;
import software.amazon.awssdk.services.s3.model.GetUrlRequest;

import java.lang.reflect.Field;
import java.net.URL;
import java.io.IOException;
import org.springframework.web.multipart.MultipartFile;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

class S3StorageAdapterTest {
    private S3Client s3;
    private S3StorageAdapter storage;

    @BeforeEach
    void setup() throws Exception {
        s3 = mock(S3Client.class);
        storage = new S3StorageAdapter(s3);
        setField("bucketName", "test-bucket");
        setField("region", "us-east-1");
        S3Utilities utilities = mock(S3Utilities.class);
        when(s3.utilities()).thenReturn(utilities);
        when(utilities.getUrl(any(GetUrlRequest.class))).thenReturn(new URL("https://bucket.example/file.png"));
    }

    @Test
    void validaEEnviaImagemParaBucket() {
        MockMultipartFile file = new MockMultipartFile("file", "profile.png", "image/png", new byte[]{1, 2, 3});
        assertTrue(storage.validateFile(file));
        assertEquals("https://bucket.example/file.png", storage.uploadFile(file, "profiles"));
        verify(s3).putObject(any(software.amazon.awssdk.services.s3.model.PutObjectRequest.class), any(software.amazon.awssdk.core.sync.RequestBody.class));
    }

    @Test
    void permitePdfBiometricoEMimeInvalidoNaoEEnviado() {
        MockMultipartFile pdf = new MockMultipartFile("file", "doc.pdf", "application/pdf", new byte[]{1});
        MockMultipartFile text = new MockMultipartFile("file", "doc.txt", "text/plain", new byte[]{1});
        assertTrue(storage.validateFile(pdf));
        assertFalse(storage.validateFile(text));
        assertFalse(storage.validateFile(null));
        assertThrows(RuntimeException.class, () -> storage.uploadFile(text, "profiles"));
        verify(s3, never()).putObject(any(software.amazon.awssdk.services.s3.model.PutObjectRequest.class), any(software.amazon.awssdk.core.sync.RequestBody.class));
    }

    @Test
    void consultaUrlEDeletaObjeto() {
        assertEquals("https://bucket.example/file.png", storage.getFileUrl("profiles/file.png"));
        storage.deleteFile("profiles/file.png");
        verify(s3).deleteObject(any(software.amazon.awssdk.services.s3.model.DeleteObjectRequest.class));
    }

    @Test
    void converteFalhasDeLeituraUploadUrlEExclusaoEmErrosDeArmazenamento() throws Exception {
        MultipartFile unreadable = mock(MultipartFile.class);
        when(unreadable.isEmpty()).thenReturn(false);
        when(unreadable.getSize()).thenReturn(1L);
        when(unreadable.getContentType()).thenReturn("image/png");
        when(unreadable.getOriginalFilename()).thenReturn("profile.png");
        when(unreadable.getInputStream()).thenThrow(new IOException("disk read failed"));
        var readFailure = assertThrows(RuntimeException.class, () -> storage.uploadFile(unreadable, "profiles"));
        assertTrue(readFailure.getMessage().contains("Erro ao ler arquivo"));

        var valid = new MockMultipartFile("file", "ok.png", "image/png", new byte[]{1});
        doThrow(new IllegalStateException("s3 unavailable")).when(s3).putObject(
                any(software.amazon.awssdk.services.s3.model.PutObjectRequest.class),
                any(software.amazon.awssdk.core.sync.RequestBody.class));
        assertTrue(assertThrows(RuntimeException.class, () -> storage.uploadFile(valid, "profiles"))
                .getMessage().contains("Erro ao fazer upload"));

        when(s3.utilities()).thenThrow(new IllegalStateException("url unavailable"));
        assertTrue(assertThrows(RuntimeException.class, () -> storage.getFileUrl("profiles/a.png"))
                .getMessage().contains("Erro ao gerar URL"));
        doThrow(new IllegalStateException("delete unavailable")).when(s3).deleteObject(any(
                software.amazon.awssdk.services.s3.model.DeleteObjectRequest.class));
        assertTrue(assertThrows(RuntimeException.class, () -> storage.deleteFile("profiles/a.png"))
                .getMessage().contains("Erro ao deletar arquivo"));
    }

    private void setField(String name, Object value) throws Exception {
        Field field = S3StorageAdapter.class.getDeclaredField(name);
        field.setAccessible(true); field.set(storage, value);
    }
}
