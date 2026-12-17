package com.hrmanagement.feature.company;

import jakarta.persistence.Table;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.hrmanagement.config.i18n.Messages;
import com.hrmanagement.dto.ApiResponse;
import com.hrmanagement.dto.ResultPaginationDTO;
import com.hrmanagement.feature.company.dto.CompanyResponse;
import com.hrmanagement.feature.company.dto.CreateCompanyRequest;
import com.hrmanagement.feature.company.dto.UpdateCompanyRequest;

import io.swagger.v3.oas.annotations.tags.Tag;

import java.net.URI;

import org.springdoc.core.annotations.ParameterObject;
import org.springframework.data.domain.Pageable;

@RestController
@RequestMapping("/api/v1/companies")
@Tag(name = "Company", description = "Endpoints for managing companies")
public class CompanyController {

    private final CompanyService companyService;

    private final Messages messages;

    public CompanyController(CompanyService companyService, Messages messages) {
        this.companyService = companyService;
        this.messages = messages;
    }

    @GetMapping
    public ResponseEntity<ApiResponse<ResultPaginationDTO>> getAll(@ParameterObject Pageable pageable) {
        ResultPaginationDTO result = companyService.getAll(pageable);
        return ResponseEntity.ok(ApiResponse.success(messages.get("success.company.list"), result));
    }

    @GetMapping("/{id}")
    public ResponseEntity<ApiResponse<CompanyResponse>> getById(@PathVariable Long id) {
        CompanyResponse response = companyService.getById(id);
        return ResponseEntity.ok(ApiResponse.success(messages.get("success.company.get"), response));
    }

    @PostMapping
    public ResponseEntity<ApiResponse<CompanyResponse>> create(
            @Valid @RequestBody CreateCompanyRequest request) {
        CompanyResponse response = companyService.create(request);
        URI location = URI.create("/api/v1/companies/" + response.id());
        return ResponseEntity.created(location)
                .body(ApiResponse.created(messages.get("success.company.create"), response));
    }

    @PutMapping
    public ResponseEntity<ApiResponse<CompanyResponse>> update(
            @Valid @RequestBody UpdateCompanyRequest request) {
        CompanyResponse response = companyService.update(request);
        return ResponseEntity.ok(ApiResponse.success(messages.get("success.company.update"), response));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<ApiResponse<Void>> delete(@PathVariable Long id) {
        companyService.delete(id);
        return ResponseEntity.ok(ApiResponse.success(messages.get("success.company.delete"), null));
    }
}
