package com.tduck.cloud.api.web.controller;

import com.tduck.cloud.form.entity.UserFormEntity;
import com.tduck.cloud.form.service.UserFormService;
import com.tduck.cloud.storage.cloud.LocalStorageService;
import com.tduck.cloud.storage.cloud.OssStorageConfig;
import com.tduck.cloud.storage.cloud.OssStorageFactory;
import com.tduck.cloud.storage.util.ImageThumbnail;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.util.ReflectionTestUtils;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class UploadThumbnailTest {
    @Test
    void formUploadKeepsOriginalAndBadImageStillUploads(@TempDir Path dir) throws Exception {
        OssStorageConfig config = new OssStorageConfig();
        config.setUploadFolder(dir.toString());
        config.setDomain("/u");
        Object previous = ReflectionTestUtils.getField(OssStorageFactory.class, "storageService");
        ReflectionTestUtils.setField(OssStorageFactory.class, "storageService", new LocalStorageService(config));
        try {
            UserFormService forms = mock(UserFormService.class);
            when(forms.getByKey("sample")).thenReturn(new UserFormEntity());
            UploadFileController controller = new UploadFileController(forms);
            ByteArrayOutputStream buffer = new ByteArrayOutputStream();
            ImageIO.write(new BufferedImage(1200, 600, BufferedImage.TYPE_INT_ARGB), "png", buffer);
            MockMultipartFile png = new MockMultipartFile("file", "sample.png", "image/png", buffer.toByteArray());
            String url = controller.uploadFormFile(png, "IMAGE", "sample").getData();
            assertTrue(url.startsWith("/u/"));
            assertArrayEquals(buffer.toByteArray(), Files.readAllBytes(dir.resolve(url.substring(3))));
            BufferedImage thumb = ImageIO.read(dir.resolve(url.substring(3) + ImageThumbnail.SUFFIX).toFile());
            assertEquals(240, thumb.getWidth());
            assertEquals(120, thumb.getHeight());

            MockMultipartFile bad = new MockMultipartFile("file", "bad.jpg", "image/jpeg", new byte[]{1, 2});
            String original = controller.uploadUserFile(bad, "IMAGE", 1L).getData().substring(3);
            assertArrayEquals(bad.getBytes(), Files.readAllBytes(dir.resolve(original)));
            assertFalse(Files.exists(dir.resolve(original + ImageThumbnail.SUFFIX)));
        } finally {
            ReflectionTestUtils.setField(OssStorageFactory.class, "storageService", previous);
        }
    }
}
