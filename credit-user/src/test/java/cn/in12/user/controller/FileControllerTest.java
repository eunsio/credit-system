package cn.in12.user.controller;

import cn.in12.common.context.LoginUser;
import cn.in12.common.context.LoginUserHolder;
import cn.in12.common.exception.BizException;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.util.ReflectionTestUtils;

import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.*;

/**
 * 文件上传/删除规则测试：登录校验、扩展名白名单、魔数校验、路径穿越防护。
 */
class FileControllerTest {

    private FileController controller;

    @TempDir
    Path uploadDir;

    private static final byte[] PNG_HEADER = new byte[]{
            (byte) 0x89, 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A, 0, 0, 0, 0
    };

    @BeforeEach
    void setUp() {
        controller = new FileController();
        ReflectionTestUtils.setField(controller, "uploadDir", uploadDir.toString());
        LoginUserHolder.set(new LoginUser(2L, "student01", "STUDENT"));
    }

    @AfterEach
    void tearDown() {
        LoginUserHolder.clear();
    }

    @Test
    void 未登录上传返回401() {
        LoginUserHolder.clear();
        MockMultipartFile file = new MockMultipartFile("file", "a.png", "image/png", PNG_HEADER);
        BizException ex = assertThrows(BizException.class, () -> controller.upload(file));
        assertEquals(401, ex.getCode());
    }

    @Test
    void 合法PNG上传成功并返回随机文件名() throws Exception {
        MockMultipartFile file = new MockMultipartFile("file", "proof.png", "image/png", PNG_HEADER);

        var result = controller.upload(file);

        assertEquals(200, result.getCode());
        String filename = result.getData().get("filename");
        assertTrue(filename.matches("[a-f0-9]{32}\\.png"), "文件名应为 32 位随机串 + 原扩展名");
        assertEquals("/uploads/" + filename, result.getData().get("url"));
        assertTrue(Files.isRegularFile(uploadDir.resolve(filename)), "文件应落盘");
    }

    @Test
    void 伪装成图片的脚本被魔数校验拒绝() {
        byte[] script = "<?php echo 1; ?>".getBytes();
        MockMultipartFile file = new MockMultipartFile("file", "evil.png", "image/png", script);

        var result = controller.upload(file);

        assertEquals(400, result.getCode());
        assertEquals("文件内容不是合法的图片格式", result.getMessage());
    }

    @Test
    void 非白名单扩展名被拒绝() {
        MockMultipartFile file = new MockMultipartFile("file", "shell.jsp", "text/plain", PNG_HEADER);

        var result = controller.upload(file);

        assertEquals(400, result.getCode());
        assertTrue(result.getMessage().contains("仅支持"));
    }

    @Test
    void 空文件被拒绝() {
        MockMultipartFile file = new MockMultipartFile("file", "empty.png", "image/png", new byte[0]);

        var result = controller.upload(file);

        assertEquals(400, result.getCode());
        assertTrue(result.getMessage().contains("文件不能为空"));
    }

    @Test
    void 超过10MB的文件被拒绝() {
        byte[] big = new byte[10 * 1024 * 1024 + 1];
        System.arraycopy(PNG_HEADER, 0, big, 0, PNG_HEADER.length);
        MockMultipartFile file = new MockMultipartFile("file", "big.png", "image/png", big);

        var result = controller.upload(file);

        assertEquals(400, result.getCode());
        assertTrue(result.getMessage().contains("10MB"));
    }

    @Test
    void 非法文件名不能删除() {
        assertEquals(400, controller.deleteFile("../etc/passwd").getCode());
        assertEquals(400, controller.deleteFile("not-a-uuid.png").getCode());
    }

    @Test
    void 合法文件名可删除且不存在时视为成功() throws Exception {
        String name = "0123456789abcdef0123456789abcdef.png";
        Path p = uploadDir.resolve(name);
        Files.write(p, PNG_HEADER);

        assertEquals(200, controller.deleteFile(name).getCode());
        assertFalse(Files.exists(p));
        assertEquals(200, controller.deleteFile(name).getCode());
    }
}
