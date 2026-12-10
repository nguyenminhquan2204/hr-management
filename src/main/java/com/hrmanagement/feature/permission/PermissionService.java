package com.hrmanagement.feature.permission;

import com.hrmanagement.dto.ResultPaginationDTO;
import com.hrmanagement.feature.permission.dto.CreatePermissionRequest;
import com.hrmanagement.feature.permission.dto.PermissionResponse;
import com.hrmanagement.feature.permission.dto.UpdatePermissionRequest;
import org.springframework.data.domain.Pageable;

public interface PermissionService {

    PermissionResponse create(CreatePermissionRequest request);

    PermissionResponse update(UpdatePermissionRequest request);

    PermissionResponse getById(Long id);

    ResultPaginationDTO getAll(Pageable pageable);

    void delete(Long id);
}
