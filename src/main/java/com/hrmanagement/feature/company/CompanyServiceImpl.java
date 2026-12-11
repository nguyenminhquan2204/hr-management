package com.hrmanagement.feature.company;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import com.hrmanagement.dto.ResultPaginationDTO;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.hrmanagement.exception.DuplicateResourceException;
import com.hrmanagement.exception.ResourceNotFoundException;
import com.hrmanagement.security.SecurityUtil;
import com.hrmanagement.feature.company.dto.CompanyResponse;
import com.hrmanagement.feature.company.dto.CreateCompanyRequest;
import com.hrmanagement.feature.company.dto.UpdateCompanyRequest;
import com.hrmanagement.feature.user.UserRepository;

@Service
public class CompanyServiceImpl implements CompanyService {

    private final CompanyRepository companyRepository;

    private final UserRepository userRepository;

    public CompanyServiceImpl(CompanyRepository companyRepository, UserRepository userRepository) {
        this.companyRepository = companyRepository;
        this.userRepository = userRepository;
    }

    @Override
    @Transactional
    public CompanyResponse create(CreateCompanyRequest request) {
        if (companyRepository.existsByName(request.name())) {
            throw new DuplicateResourceException("Company", "name", request.name());
        }

        Company company = new Company();
        company.setName(request.name());
        company.setDescription(request.description());
        company.setAddress(request.address());
        company.setLogo(request.logo());

        Company saved = companyRepository.save(company);
        return CompanyResponse.fromEntity(saved);
    }

    @Override
    @Transactional
    public CompanyResponse update(UpdateCompanyRequest request) {
        Company company = companyRepository.findById(request.id())
                .orElseThrow(() -> new ResourceNotFoundException("Company", "id", request.id()));

        if (companyRepository.existsByNameAndIdNot(request.name(), request.id())) {
            throw new DuplicateResourceException("Company", "name", request.name());
        }

        company.setName(request.name());
        company.setDescription(request.description());
        company.setAddress(request.address());
        company.setLogo(request.logo());

        Company saved = companyRepository.save(company);
        return CompanyResponse.fromEntity(saved);
    }

    @Override
    public CompanyResponse getById(Long id) {
        Company company = companyRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Company", "id", id));
        return CompanyResponse.fromEntity(company);
    }

    @Override
    public ResultPaginationDTO getAll(Pageable pageable) {
        Page<CompanyResponse> pageResult = companyRepository.findAll(pageable)
                .map(CompanyResponse::fromEntity);
        return ResultPaginationDTO.fromPage(pageResult);
    }

    @Override
    @Transactional
    public void delete(Long id) {
        Company entity = companyRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Company", "id", id));
        // Soft delete: row stays in DB, hidden by @SQLRestriction, deleted_by comes from the caller
        entity.softDelete(SecurityUtil.getCurrentUserId().orElse(null));
        // Users are not deleted with the company: they just lose the company link
        userRepository.clearCompany(id);
    }
}
