package com.campusmarket.app.module.system.upload;

import com.campusmarket.app.web.auth.AuthPrincipal;
import com.campusmarket.app.web.auth.CurrentUser;
import com.campusmarket.common.api.ErrorCode;
import com.campusmarket.common.api.Result;
import com.campusmarket.common.exception.BizException;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;

@Tag(name = "upload", description = "图片上传")
@RestController
@RequestMapping("/upload")
public class UploadController {

    private final UploadService uploadService;

    public UploadController(UploadService uploadService) {
        this.uploadService = uploadService;
    }

    @Operation(
            summary = "上传图片",
            description = "multipart/form-data，字段名 file；≤5MB；真实格式限 jpg/png/webp（按文件头判断，不看扩展名）；服务端压至长边 1080 并生成 360 缩略图，统一存为 jpg"
    )
    @PostMapping("/image")
    public Result<UploadService.UploadVO> uploadImage(@CurrentUser AuthPrincipal principal,
                                                      @RequestParam("file") MultipartFile file) {
        if (file == null || file.isEmpty()) {
            throw BizException.paramInvalid("请选择要上传的图片");
        }
        byte[] content;
        try {
            content = file.getBytes();
        } catch (IOException e) {
            throw new BizException(ErrorCode.UPLOAD_FAILED, "图片读取失败，请重试", e);
        }
        return Result.ok(uploadService.upload(principal.uid(), content));
    }
}
