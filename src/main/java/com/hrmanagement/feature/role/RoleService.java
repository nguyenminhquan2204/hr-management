package com.hrmanagement.feature.role;

import com.hrmanagement.dto.ResultPaginationDTO;
import com.hrmanagement.feature.role.dto.CreateRoleRequest;
import com.hrmanagement.feature.role.dto.RoleResponse;
import com.hrmanagement.feature.role.dto.UpdateRoleRequest;
import org.springframework.data.domain.Pageable;

public interface RoleService {

    RoleResponse create(CreateRoleRequest request);

    RoleResponse update(UpdateRoleRequest request);

    RoleResponse getById(Long id);

    ResultPaginationDTO getAll(Pageable pageable);

    void delete(Long id);
}
