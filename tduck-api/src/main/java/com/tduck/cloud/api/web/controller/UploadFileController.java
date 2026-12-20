package com.tduck.cloud.api.web.controller;

import cn.hutool.core.io.FileUtil;
import cn.hutool.core.util.CharUtil;
import cn.hutool.core.util.IdUtil;
import cn.hutool.crypto.SecureUtil;
import com.tduck.cloud.common.util.Result;
import com.tduck.cloud.storage.cloud.OssStorageFactory;
import com.tduck.cloud.storage.util.MimeTypeUtils;
import com.tduck.cloud.form.entity.UserFormEntity;
import com.tduck.cloud.form.service.UserFormService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import javax.annotation.security.PermitAll;
import java.io.IOException;
import java.io.InputStream;
import com.tduck.cloud.storage.util.ImageThumbnail;
import com.tduck.cloud.storage.cloud.OssStorageService;
import lombok.extern.slf4j.Slf4j;

/**
 * 表单文件上传
 *
 * @author : smalljop
 * @description : 上传文件
 * @create : 2020-11-27 14:00
 **/
@Slf4j
@RestController
@RequiredArgsConstructor
public class UploadFileController {

    private final UserFormService userFormService;


    /**
     * 上传用户文件
     * <p>
     * 用户Id MD5加密 同一个用户的文件放在一个目录下
     *
     * @param file
     * @param userId
     * @return
     * @throws IOException
     */
    @PostMapping("/user/file/upload")
    public Result<String> uploadUserFile(@RequestParam("file") MultipartFile file,
                                         @RequestParam(value = "fileType", required = false, defaultValue = "DEFAULT") String fileType,
                                         @RequestAttribute Long userId) throws IOException {
        String path = SecureUtil.md5(String.valueOf(userId)) +
                CharUtil.SLASH +
                IdUtil.simpleUUID() +
                CharUtil.DOT +
                FileUtil.extName(file.getOriginalFilename());
        OssStorageFactory.checkAllowedExtension(file, MimeTypeUtils.MimeTypeEnum.valueOf(fileType).getExtensions());
        String url = uploadWithThumbnail(file, path);
        return Result.success(url);
    }


    /**
     * 表单文件上传
     *
     * @param file    文件
     * @param formKey 表单key
     * @return 文件地址
     * @throws IOException IO异常
     */
    @PostMapping("/form/file/upload/{formKey}")
    @PermitAll
    public Result<String> uploadFormFile(@RequestParam("file") MultipartFile file,
                                         @RequestParam(value = "fileType", required = false, defaultValue = "DEFAULT") String fileType,
                                         @PathVariable("formKey") String formKey) throws IOException {
        UserFormEntity form = userFormService.getByKey(formKey);
        if (form == null) {
            return Result.failed("表单不存在或已下线");
        }
        String path = SecureUtil.md5(formKey) +
                CharUtil.SLASH +
                IdUtil.simpleUUID() +
                CharUtil.DOT +
                FileUtil.extName(file.getOriginalFilename());
        OssStorageFactory.checkAllowedExtension(file, MimeTypeUtils.MimeTypeEnum.valueOf(fileType).getExtensions());
        String url = uploadWithThumbnail(file, path);
        return Result.success(url);
    }

    private String uploadWithThumbnail(MultipartFile file, String path) throws IOException {
        OssStorageService storage = OssStorageFactory.getStorageService();
        String url;
        try (InputStream original = file.getInputStream()) {
            url = storage.upload(original, path);
        }
        if (url != null && !url.isEmpty() && ImageThumbnail.supports(path) && file.getSize() <= 32L * 1024 * 1024) {
            try (InputStream input = file.getInputStream()) {
                storage.upload(ImageThumbnail.create(input), path + ImageThumbnail.SUFFIX);
            } catch (IOException | RuntimeException ex) {
                log.warn("缩略图生成或保存失败，保留原图 {}", path, ex);
            }
        }
        return url;
    }
}
