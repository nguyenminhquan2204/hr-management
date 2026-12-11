package com.hrmanagement.feature.permission;

import java.util.Collection;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface PermissionRepository extends JpaRepository<Permission, Long> {

    boolean existsByApiPathAndMethod(String apiPath, String method);

    boolean existsByApiPathAndMethodAndIdNot(String apiPath, String method, Long id);

    // Native hard delete: the soft delete would keep the (api_path, method) unique key
    // and block adding the same endpoint again later.
    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query(value = "DELETE FROM permission_role WHERE permission_id IN (:ids)", nativeQuery = true)
    void deleteRoleLinksByPermissionIds(@Param("ids") Collection<Long> ids);

    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query(value = "DELETE FROM permissions WHERE id IN (:ids)", nativeQuery = true)
    void hardDeleteByIds(@Param("ids") Collection<Long> ids);
}
