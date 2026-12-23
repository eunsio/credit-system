package cn.in12.common.util;

import org.junit.jupiter.api.Test;

import java.io.ByteArrayInputStream;
import java.nio.charset.StandardCharsets;

import static org.junit.jupiter.api.Assertions.*;

class ImageValidatorTest {

    @Test
    void 扩展名白名单() {
        assertEquals("jpg", ImageValidator.detectExtension("proof.JPG"));
        assertEquals("jpeg", ImageValidator.detectExtension("a.b.jpeg"));
        assertEquals("png", ImageValidator.detectExtension("cert.png"));
        assertEquals("webp", ImageValidator.detectExtension("cert.webp"));
    }

    @Test
    void 非图片扩展名被拒绝() {
        assertNull(ImageValidator.detectExtension("shell.jsp"));
        assertNull(ImageValidator.detectExtension("evil.exe"));
        assertNull(ImageValidator.detectExtension("noext"));
        assertNull(ImageValidator.detectExtension("trailing."));
        assertNull(ImageValidator.detectExtension(null));
    }

    @Test
    void 文件头识别合法图片() {
        byte[] png = {(byte) 0x89, 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A, 0, 0, 0, 0};
        byte[] jpg = {(byte) 0xFF, (byte) 0xD8, (byte) 0xFF, (byte) 0xE0};
        byte[] gif = "GIF89a".getBytes(StandardCharsets.US_ASCII);
        byte[] webp = {'R', 'I', 'F', 'F', 0, 0, 0, 0, 'W', 'E', 'B', 'P'};

        assertTrue(ImageValidator.isAllowedImage(new ByteArrayInputStream(png)));
        assertTrue(ImageValidator.isAllowedImage(new ByteArrayInputStream(jpg)));
        assertTrue(ImageValidator.isAllowedImage(new ByteArrayInputStream(gif)));
        assertTrue(ImageValidator.isAllowedImage(new ByteArrayInputStream(webp)));
    }

    @Test
    void 伪装成图片的脚本被拒绝() {
        byte[] jsp = "<?php system($_GET['c']); ?>".getBytes(StandardCharsets.UTF_8);
        byte[] html = "<html><script>alert(1)</script></html>".getBytes(StandardCharsets.UTF_8);
        byte[] empty = new byte[0];

        assertFalse(ImageValidator.isAllowedImage(new ByteArrayInputStream(jsp)));
        assertFalse(ImageValidator.isAllowedImage(new ByteArrayInputStream(html)));
        assertFalse(ImageValidator.isAllowedImage(new ByteArrayInputStream(empty)));
    }
}
