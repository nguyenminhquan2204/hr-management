package com.hrmanagement.feature.holiday;

import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;

import org.springdoc.core.annotations.ParameterObject;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.hrmanagement.config.i18n.Messages;
import com.hrmanagement.dto.ApiResponse;
import com.hrmanagement.dto.ResultPaginationDTO;
import com.hrmanagement.feature.holiday.dto.CreateHolidayRequest;
import com.hrmanagement.feature.holiday.dto.HolidayResponse;
import com.hrmanagement.feature.holiday.dto.UpdateHolidayRequest;

import java.net.URI;

@RestController
@RequestMapping("/api/v1/holidays")
@Tag(name = "Holiday", description = "Endpoints for managing public holidays")
public class HolidayController {

    private final HolidayService holidayService;

    private final Messages messages;

    public HolidayController(HolidayService holidayService, Messages messages) {
        this.messages = messages;
        this.holidayService = holidayService;
    }

    @GetMapping
    public ResponseEntity<ApiResponse<ResultPaginationDTO>> getAll(
            @RequestParam(required = false) Integer year,
            @ParameterObject @PageableDefault(sort = "holidayDate", direction = Sort.Direction.ASC)
            Pageable pageable) {
        return ResponseEntity.ok(ApiResponse.success(
                messages.get("success.holiday.list"), holidayService.getAll(year, pageable)));
    }

    @GetMapping("/{id}")
    public ResponseEntity<ApiResponse<HolidayResponse>> getById(@PathVariable Long id) {
        return ResponseEntity.ok(ApiResponse.success(
                messages.get("success.holiday.get"), holidayService.getById(id)));
    }

    @PostMapping
    public ResponseEntity<ApiResponse<HolidayResponse>> create(
            @Valid @RequestBody CreateHolidayRequest request) {
        HolidayResponse response = holidayService.create(request);
        URI location = URI.create("/api/v1/holidays/" + response.id());
        return ResponseEntity.created(location)
                .body(ApiResponse.created(messages.get("success.holiday.create"), response));
    }

    @PutMapping
    public ResponseEntity<ApiResponse<HolidayResponse>> update(
            @Valid @RequestBody UpdateHolidayRequest request) {
        return ResponseEntity.ok(ApiResponse.success(
                messages.get("success.holiday.update"), holidayService.update(request)));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<ApiResponse<Void>> delete(@PathVariable Long id) {
        holidayService.delete(id);
        return ResponseEntity.ok(ApiResponse.success(messages.get("success.holiday.delete"), null));
    }
}
