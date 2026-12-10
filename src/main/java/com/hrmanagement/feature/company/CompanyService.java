package com.hrmanagement.feature.company;

import com.hrmanagement.dto.ResultPaginationDTO;
import com.hrmanagement.feature.company.dto.CompanyResponse;
import org.springframework.data.domain.Pageable;
import com.hrmanagement.feature.company.dto.CreateCompanyRequest;
import com.hrmanagement.feature.company.dto.UpdateCompanyRequest;

public interface CompanyService {

    CompanyResponse create(CreateCompanyRequest request);

    CompanyResponse update(UpdateCompanyRequest request);

    CompanyResponse getById(Long id);

    ResultPaginationDTO getAll(Pageable pageable);

    void delete(Long id);
}
