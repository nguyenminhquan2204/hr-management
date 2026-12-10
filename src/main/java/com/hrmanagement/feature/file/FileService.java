package com.hrmanagement.feature.file;

import org.springframework.web.multipart.MultipartFile;

import com.hrmanagement.feature.file.dto.FileUploadResponse;

public interface FileService {

    FileUploadResponse upload(MultipartFile file, String folder);
}
