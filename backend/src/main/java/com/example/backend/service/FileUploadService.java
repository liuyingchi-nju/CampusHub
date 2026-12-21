package com.example.backend.service;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import com.example.backend.exception.BusinessException;

/**
 * 本地图片上传服务。
 */
@Service
public class FileUploadService {

    private static final Set<String> ALLOWED_EXTENSIONS = Set.of("jpg", "jpeg", "png", "gif", "webp");
    private static final Map<String, String> CONTENT_TYPE_EXTENSIONS = Map.of(
            "image/jpeg", "jpg",
            "image/png", "png",
            "image/gif", "gif",
            "image/webp", "webp");
    private static final long MAX_GENERATED_IMAGE_BYTES = 20L * 1024 * 1024;

    private final Path uploadDirectory;

    /**
     * 创建文件上传服务。
     *
     * @param uploadDirectory 上传目录
     */
    public FileUploadService(@Value("${app.upload-dir:uploads/images}") String uploadDirectory) {
        this.uploadDirectory = Path.of(uploadDirectory).toAbsolutePath().normalize();
    }

    /**
     * 保存单张图片并返回可访问地址。
     *
     * @param file 上传图片
     * @return 图片访问地址
     */
    @Transactional
    public String uploadImage(MultipartFile file) {
        if (file == null || file.isEmpty()) {
            throw new BusinessException(HttpStatus.BAD_REQUEST, "请选择要上传的图片");
        }
        if (file.getContentType() == null || !file.getContentType().startsWith("image/")) {
            throw new BusinessException(HttpStatus.BAD_REQUEST, "只允许上传图片");
        }
        String extension = extensionOf(file.getOriginalFilename());
        if (!ALLOWED_EXTENSIONS.contains(extension)) {
            throw new BusinessException(HttpStatus.BAD_REQUEST, "不支持的图片格式");
        }
        try {
            return saveBytes(file.getBytes(), extension);
        } catch (IOException exception) {
            throw new BusinessException(HttpStatus.INTERNAL_SERVER_ERROR, "图片保存失败");
        }
    }

    /**
     * 保存 AI 生成的图片字节并返回可访问地址。
     *
     * @param imageBytes 图片字节
     * @param contentType 图片 MIME 类型
     * @return 图片访问地址
     */
    public String uploadGeneratedImage(byte[] imageBytes, String contentType) {
        if (imageBytes == null || imageBytes.length == 0) {
            throw new BusinessException(HttpStatus.BAD_GATEWAY, "AI 图片生成服务未返回有效图片");
        }
        if (imageBytes.length > MAX_GENERATED_IMAGE_BYTES) {
            throw new BusinessException(HttpStatus.BAD_GATEWAY, "AI 生成的图片文件过大");
        }
        String normalizedType = contentType == null ? "" : contentType.split(";", 2)[0].trim().toLowerCase(Locale.ROOT);
        String extension = CONTENT_TYPE_EXTENSIONS.get(normalizedType);
        if (extension == null) {
            throw new BusinessException(HttpStatus.BAD_GATEWAY, "AI 图片生成服务返回了不支持的图片格式");
        }
        try {
            return saveBytes(imageBytes, extension);
        } catch (IOException exception) {
            throw new BusinessException(HttpStatus.INTERNAL_SERVER_ERROR, "生成图片保存失败");
        }
    }

    /**
     * 将图片字节写入上传目录。
     *
     * @param imageBytes 图片字节
     * @param extension 图片扩展名
     * @return 图片访问地址
     */
    private String saveBytes(byte[] imageBytes, String extension) throws IOException {
        String filename = UUID.randomUUID().toString().replace("-", "") + "." + extension;
        Files.createDirectories(uploadDirectory);
        Path destination = uploadDirectory.resolve(filename).normalize();
        if (!uploadDirectory.equals(destination.getParent())) {
            throw new BusinessException(HttpStatus.BAD_REQUEST, "文件名不合法");
        }
        Files.write(destination, imageBytes);
        return "/api/files/" + filename;
    }

    /**
     * 从原始文件名提取小写扩展名。
     *
     * @param originalFilename 原始文件名
     * @return 扩展名
     */
    private String extensionOf(String originalFilename) {
        if (originalFilename == null || !originalFilename.contains(".")) {
            return "";
        }
        return originalFilename.substring(originalFilename.lastIndexOf('.') + 1)
                .toLowerCase(Locale.ROOT);
    }
}
