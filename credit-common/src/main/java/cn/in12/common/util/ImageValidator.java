package cn.in12.common.util;

import java.io.IOException;
import java.io.InputStream;
import java.util.Locale;
import java.util.Set;

/**
 * 图片文件白名单校验：扩展名 + 文件头魔数双重校验，防止上传伪装的可执行/脚本文件。
 */
public final class ImageValidator {

    private static final Set<String> ALLOWED_EXT = Set.of("jpg", "jpeg", "png", "gif", "webp");

    private ImageValidator() {
    }

    public static String detectExtension(String originalFilename) {
        if (originalFilename == null) {
            return null;
        }
        int dot = originalFilename.lastIndexOf('.');
        if (dot < 0 || dot == originalFilename.length() - 1) {
            return null;
        }
        String ext = originalFilename.substring(dot + 1).toLowerCase(Locale.ROOT);
        return ALLOWED_EXT.contains(ext) ? ext : null;
    }

    /**
     * 通过文件头判断是否为受支持的图片格式。
     */
    public static boolean isAllowedImage(InputStream in) {
        try {
            byte[] header = in.readNBytes(12);
            if (header.length < 4) {
                return false;
            }
            // JPEG: FF D8 FF
            if ((header[0] & 0xFF) == 0xFF && (header[1] & 0xFF) == 0xD8 && (header[2] & 0xFF) == 0xFF) {
                return true;
            }
            // PNG: 89 50 4E 47 0D 0A 1A 0A
            if (header.length >= 8 && (header[0] & 0xFF) == 0x89 && (header[1] & 0xFF) == 0x50
                    && (header[2] & 0xFF) == 0x4E && (header[3] & 0xFF) == 0x47
                    && (header[4] & 0xFF) == 0x0D && (header[5] & 0xFF) == 0x0A
                    && (header[6] & 0xFF) == 0x1A && (header[7] & 0xFF) == 0x0A) {
                return true;
            }
            // GIF: 47 49 46 38
            if (header.length >= 6 && (header[0] & 0xFF) == 0x47 && (header[1] & 0xFF) == 0x49
                    && (header[2] & 0xFF) == 0x46 && (header[3] & 0xFF) == 0x38) {
                return true;
            }
            // WEBP: RIFF....WEBP
            if (header.length >= 12 && (header[0] & 0xFF) == 0x52 && (header[1] & 0xFF) == 0x49
                    && (header[2] & 0xFF) == 0x46 && (header[3] & 0xFF) == 0x46
                    && (header[8] & 0xFF) == 0x57 && (header[9] & 0xFF) == 0x45
                    && (header[10] & 0xFF) == 0x42 && (header[11] & 0xFF) == 0x50) {
                return true;
            }
            return false;
        } catch (IOException e) {
            return false;
        }
    }
}
