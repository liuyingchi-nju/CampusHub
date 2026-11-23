package com.example.backend.controller;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import com.example.backend.dto.ApiResponse;
import com.example.backend.dto.file.FileUploadResponse;
import com.example.backend.service.FileUploadService;

/**
 * 图片上传接口。
 */
@RestController
@RequestMapping("/api/v1/files")
public class FileUploadController {

    private final FileUploadService fileUploadService;

    /**
     * 创建文件上传接口控制器。
     *
     * @param fileUploadService 文件上传服务
     */
    public FileUploadController(FileUploadService fileUploadService) {
        this.fileUploadService = fileUploadService;
    }

    /**
     * 上传一张图片。
     *
     * @param file 图片文件
     * @return HTTP 201 和图片地址
     */
    @PostMapping("/upload")
    @ResponseStatus(HttpStatus.CREATED)
    public ApiResponse<FileUploadResponse> upload(@RequestParam("file") MultipartFile file) {
        return ApiResponse.created(new FileUploadResponse(fileUploadService.uploadImage(file)));
    }
}
