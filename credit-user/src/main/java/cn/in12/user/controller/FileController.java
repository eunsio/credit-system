package cn.in12.user.controller;

import cn.in12.common.Result;
import cn.in12.common.util.ImageValidator;
import cn.in12.common.web.AuthGuard;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

@Tag(name = "文件上传")
@RestController
@RequestMapping("/user")
public class FileController {

    private static final long MAX_FILE_SIZE = 10L * 1024 * 1024;

    @Value("${file.upload-dir:uploads}")
    private String uploadDir;

    private Path getUploadPath() {
        return Paths.get(uploadDir).toAbsolutePath().normalize();
    }

    @Operation(summary = "上传图片文件")
    @PostMapping("/upload")
    public Result<Map<String, String>> upload(@RequestParam("file") MultipartFile file) {
        AuthGuard.requireLogin();
        if (file.isEmpty()) {
            return Result.error(400, "文件不能为空");
        }
        if (file.getSize() > MAX_FILE_SIZE) {
            return Result.error(400, "文件大小不能超过 10MB");
        }

        String originalFilename = file.getOriginalFilename();
        String ext = ImageValidator.detectExtension(originalFilename);
        if (ext == null) {
            return Result.error(400, "仅支持 jpg/jpeg/png/gif/webp 格式的图片");
        }

        try (InputStream in = file.getInputStream()) {
            if (!ImageValidator.isAllowedImage(in)) {
                return Result.error(400, "文件内容不是合法的图片格式");
            }
        } catch (IOException e) {
            return Result.error(500, "文件读取失败");
        }

        String newFilename = UUID.randomUUID().toString().replace("-", "") + "." + ext;

        try {
            Path uploadPath = getUploadPath();
            if (!Files.exists(uploadPath)) {
                Files.createDirectories(uploadPath);
            }
            Path dest = uploadPath.resolve(newFilename).normalize();
            try (InputStream in = file.getInputStream()) {
                Files.copy(in, dest, StandardCopyOption.REPLACE_EXISTING);
            }

            String url = "/uploads/" + newFilename;
            Map<String, String> data = new HashMap<>();
            data.put("url", url);
            data.put("filename", newFilename);
            return Result.success(data);
        } catch (IOException e) {
            return Result.error(500, "文件上传失败");
        }
    }

    @Operation(summary = "删除已上传的图片")
    @DeleteMapping("/file/{filename}")
    public Result<String> deleteFile(@PathVariable("filename") String filename) {
        AuthGuard.requireLogin();
        if (filename == null || !filename.matches("[a-f0-9]{32}\\.(jpg|jpeg|png|gif|webp)")) {
            return Result.error(400, "非法文件名");
        }
        try {
            Path uploadPath = getUploadPath();
            Path filePath = uploadPath.resolve(filename).normalize();
            if (!filePath.startsWith(uploadPath)) {
                return Result.error(400, "非法路径");
            }
            if (Files.exists(filePath) && Files.isRegularFile(filePath)) {
                Files.delete(filePath);
            }
            return Result.success("删除成功");
        } catch (IOException e) {
            return Result.error(500, "删除失败");
        }
    }
}
