package com.hrmanagement.feature.permission;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import com.hrmanagement.dto.ResultPaginationDTO;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.hrmanagement.exception.DuplicateResourceException;
import com.hrmanagement.exception.ResourceNotFoundException;
import com.hrmanagement.security.SecurityUtil;
import com.hrmanagement.feature.permission.dto.CreatePermissionRequest;
import com.hrmanagement.feature.permission.dto.PermissionResponse;
import com.hrmanagement.feature.permission.dto.UpdatePermissionRequest;

@Service
public class PermissionServiceImpl implements PermissionService {

    private final PermissionRepository permissionRepository;

    public PermissionServiceImpl(PermissionRepository permissionRepository) {
        this.permissionRepository = permissionRepository;
    }

    @Override
    @Transactional
    public PermissionResponse create(CreatePermissionRequest request) {
        if (permissionRepository.existsByApiPathAndMethod(request.apiPath(), request.method())) {
            throw new DuplicateResourceException("Permission", "apiPath + method",
                    request.apiPath() + " [" + request.method() + "]");
        }

        Permission permission = new Permission();
        permission.setName(request.name());
        permission.setApiPath(request.apiPath());
        permission.setMethod(request.method());
        permission.setModule(request.module());

        Permission saved = permissionRepository.save(permission);
        return PermissionResponse.fromEntity(saved);
    }

    @Override
    @Transactional
    public PermissionResponse update(UpdatePermissionRequest request) {
        Permission permission = permissionRepository.findById(request.id())
                .orElseThrow(() -> new ResourceNotFoundException("Permission", "id", request.id()));

        if (permissionRepository.existsByApiPathAndMethodAndIdNot(
                request.apiPath(), request.method(), request.id())) {
            throw new DuplicateResourceException("Permission", "apiPath + method",
                    request.apiPath() + " [" + request.method() + "]");
        }

        permission.setName(request.name());
        permission.setApiPath(request.apiPath());
        permission.setMethod(request.method());
        permission.setModule(request.module());

        Permission saved = permissionRepository.save(permission);
        return PermissionResponse.fromEntity(saved);
    }

    @Override
    public PermissionResponse getById(Long id) {
        Permission permission = permissionRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Permission", "id", id));
        return PermissionResponse.fromEntity(permission);
    }

    @Override
    public ResultPaginationDTO getAll(Pageable pageable) {
        Page<PermissionResponse> pageResult = permissionRepository.findAll(pageable)
                .map(PermissionResponse::fromEntity);
        return ResultPaginationDTO.fromPage(pageResult);
    }

    @Override
    @Transactional
    public void delete(Long id) {
        Permission entity = permissionRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Permission", "id", id));
        // Soft delete: row stays in DB, hidden by @SQLRestriction, deleted_by comes from the caller
        entity.softDelete(SecurityUtil.getCurrentUserId().orElse(null));
    }
}
