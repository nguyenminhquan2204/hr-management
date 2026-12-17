package com.hrmanagement.feature.attendance;

import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import jakarta.validation.Valid;

import org.springdoc.core.annotations.ParameterObject;
import org.springframework.data.domain.Pageable;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.hrmanagement.config.OpenAPIConfig;
import com.hrmanagement.config.i18n.Messages;
import com.hrmanagement.dto.ApiResponse;
import com.hrmanagement.dto.ResultPaginationDTO;
import com.hrmanagement.feature.attendance.dto.AttendanceCheckRequest;
import com.hrmanagement.feature.attendance.dto.AttendanceResponse;
import com.hrmanagement.feature.attendance.dto.CreateAttendanceRequest;
import com.hrmanagement.feature.attendance.dto.UpdateAttendanceRequest;

import io.swagger.v3.oas.annotations.tags.Tag;

import java.net.URI;

@RestController
@RequestMapping("/api/v1/attendances")
@Tag(name = "Attendance", description = "Endpoints for managing attendance records")
public class AttendanceController {

    private final AttendanceService attendanceService;

    private final Messages messages;

    public AttendanceController(AttendanceService attendanceService, Messages messages) {
        this.messages = messages;
        this.attendanceService = attendanceService;
    }

    @GetMapping
    public ResponseEntity<ApiResponse<ResultPaginationDTO>> getAll(@ParameterObject Pageable pageable) {
        return ResponseEntity.ok(ApiResponse.success(
                messages.get("success.attendance.list"), attendanceService.getAll(pageable)));
    }

    @GetMapping("/{id}")
    public ResponseEntity<ApiResponse<AttendanceResponse>> getById(@PathVariable Long id) {
        return ResponseEntity.ok(ApiResponse.success(
                messages.get("success.attendance.get"), attendanceService.getById(id)));
    }

    @PostMapping
    public ResponseEntity<ApiResponse<AttendanceResponse>> create(
            @Valid @RequestBody CreateAttendanceRequest request) {
        AttendanceResponse response = attendanceService.create(request);
        URI location = URI.create("/api/v1/attendances/" + response.id());
        return ResponseEntity.created(location)
                .body(ApiResponse.created(messages.get("success.attendance.create"), response));
    }

    // Overrides the global Bearer requirement: this endpoint uses the API key only
    @SecurityRequirement(name = OpenAPIConfig.API_KEY_SCHEME)
    @PostMapping("/check-in")
    public ResponseEntity<ApiResponse<AttendanceResponse>> checkIn(
            @Valid @RequestBody AttendanceCheckRequest request) {
        return ResponseEntity.ok(ApiResponse.success(
                messages.get("success.attendance.checkIn"), attendanceService.checkIn(request.email())));
    }

    @SecurityRequirement(name = OpenAPIConfig.API_KEY_SCHEME)
    @PostMapping("/check-out")
    public ResponseEntity<ApiResponse<AttendanceResponse>> checkOut(
            @Valid @RequestBody AttendanceCheckRequest request) {
        return ResponseEntity.ok(ApiResponse.success(
                messages.get("success.attendance.checkOut"), attendanceService.checkOut(request.email())));
    }

    @PutMapping
    public ResponseEntity<ApiResponse<AttendanceResponse>> update(
            @Valid @RequestBody UpdateAttendanceRequest request) {
        return ResponseEntity.ok(ApiResponse.success(
                messages.get("success.attendance.update"), attendanceService.update(request)));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<ApiResponse<Void>> delete(@PathVariable Long id) {
        attendanceService.delete(id);
        return ResponseEntity.ok(ApiResponse.success(messages.get("success.attendance.delete"), null));
    }
}
