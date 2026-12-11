package com.hrmanagement.feature.user;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.hrmanagement.dto.ResultPaginationDTO;
import com.hrmanagement.exception.DuplicateResourceException;
import com.hrmanagement.exception.ResourceNotFoundException;
import com.hrmanagement.feature.attendance.AttendanceRepository;
import com.hrmanagement.feature.auth.RefreshTokenRepository;
import com.hrmanagement.feature.company.Company;
import com.hrmanagement.feature.company.CompanyRepository;
import com.hrmanagement.security.SecurityUtil;
import com.hrmanagement.feature.role.Role;
import com.hrmanagement.feature.role.RoleRepository;
import com.hrmanagement.feature.user.dto.CreateUserRequest;
import com.hrmanagement.feature.user.dto.UpdateUserRequest;
import com.hrmanagement.feature.user.dto.UserFilterRequest;
import com.hrmanagement.feature.user.dto.UserResponse;

import org.springframework.data.jpa.domain.PredicateSpecification;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

@Service
public class UserServiceImpl implements UserService {

    private final UserRepository userRepository;
    private final CompanyRepository companyRepository;
    private final RoleRepository roleRepository;
    private final PasswordEncoder passwordEncoder;
    private final AttendanceRepository attendanceRepository;
    private final RefreshTokenRepository refreshTokenRepository;

    public UserServiceImpl(UserRepository userRepository,
            CompanyRepository companyRepository,
            RoleRepository roleRepository,
            PasswordEncoder passwordEncoder,
            AttendanceRepository attendanceRepository,
            RefreshTokenRepository refreshTokenRepository) {
        this.attendanceRepository = attendanceRepository;
        this.refreshTokenRepository = refreshTokenRepository;
        this.userRepository = userRepository;
        this.companyRepository = companyRepository;
        this.roleRepository = roleRepository;
        this.passwordEncoder = passwordEncoder;
    }

    @Override
    @Transactional
    public UserResponse create(CreateUserRequest request) {
        if (userRepository.existsByEmail(request.email())) {
            throw new DuplicateResourceException("User", "email", request.email());
        }

        Company company = resolveCompany(request.companyId());
        List<Role> roles = resolveRoles(request.roleIds());

        User user = new User();
        user.setName(request.name());
        user.setEmail(request.email());
        user.setPassword(passwordEncoder.encode(request.password()));
        user.setAge(request.age());
        user.setAddress(request.address());
        user.setGender(request.gender());
        user.setCompany(company);
        user.setRoles(roles);
        user.setAvatar(request.avatar());

        User saved = userRepository.save(user);
        return UserResponse.fromEntity(saved);
    }

    @Override
    @Transactional
    public UserResponse update(UpdateUserRequest request) {
        User user = userRepository.findById(request.id())
                .orElseThrow(() -> new ResourceNotFoundException("User", "id", request.id()));

        if (userRepository.existsByEmailAndIdNot(request.email(), request.id())) {
            throw new DuplicateResourceException("User", "email", request.email());
        }

        Company company = resolveCompany(request.companyId());
        List<Role> roles = resolveRoles(request.roleIds());

        user.setName(request.name());
        user.setEmail(request.email());
        user.setAge(request.age());
        user.setAddress(request.address());
        user.setGender(request.gender());
        user.setAvatar(request.avatar());
        user.setCompany(company);
        user.setRoles(roles);

        User saved = userRepository.save(user);
        return UserResponse.fromEntity(saved);
    }

    @Override
    @Transactional(readOnly = true)
    public UserResponse getById(Long id) {
        User user = userRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("User", "id", id));
        return UserResponse.fromEntity(user);
    }

    @Override
    @Transactional(readOnly = true)
    public ResultPaginationDTO filter(UserFilterRequest filter, Pageable pageable) {
        PredicateSpecification<User> spec = UserSpecification.build(filter);
        Page<UserResponse> pageResult = userRepository.findBy(spec,
                q -> q.page(pageable))
                .map(UserResponse::fromEntity);
        return ResultPaginationDTO.fromPage(pageResult);
    }

    @Override
    @Transactional
    public void delete(Long id) {
        User user = userRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("User", "id", id));
        Long deletedBy = SecurityUtil.getCurrentUserId().orElse(null);
        // Soft delete: row stays in DB, hidden by @SQLRestriction
        user.softDelete(deletedBy);
        // Related data: revoke login tokens and hide the user's attendance records
        refreshTokenRepository.revokeAllByUserId(id);
        attendanceRepository.softDeleteAllByUserId(id, Instant.now(), deletedBy);
    }

    private Company resolveCompany(Long companyId) {
        if (companyId == null) {
            return null;
        }
        return companyRepository.findById(companyId)
                .orElseThrow(() -> new ResourceNotFoundException("Company", "id", companyId));
    }

    private List<Role> resolveRoles(List<Long> roleIds) {
        if (roleIds == null || roleIds.isEmpty()) {
            return new ArrayList<>();
        }

        List<Long> uniqueIds = roleIds.stream().distinct().toList();
        List<Role> found = roleRepository.findAllById(uniqueIds);

        if (found.size() != uniqueIds.size()) {
            Set<Long> foundIds = found.stream()
                    .map(Role::getId)
                    .collect(Collectors.toSet());
            Long missingId = uniqueIds.stream()
                    .filter(id -> !foundIds.contains(id))
                    .findFirst()
                    .orElseThrow();
            throw new ResourceNotFoundException("Role", "id", missingId);
        }

        return found;
    }
}
