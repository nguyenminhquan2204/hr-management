package com.hrmanagement.feature.statistic;

import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.hrmanagement.dto.ApiResponse;
import com.hrmanagement.feature.statistic.dto.RecomputeRequest;
import com.hrmanagement.feature.statistic.dto.RecomputeResponse;

@RestController
@RequestMapping("/api/v1/statistics/attendance")
@Tag(name = "Statistic", description = "Attendance statistics")
public class StatisticController {

    private final DailySummaryService dailySummaryService;

    public StatisticController(DailySummaryService dailySummaryService) {
        this.dailySummaryService = dailySummaryService;
    }

    @PostMapping("/recompute")
    public ResponseEntity<ApiResponse<RecomputeResponse>> recompute(
            @Valid @RequestBody RecomputeRequest request) {
        return ResponseEntity.ok(ApiResponse.success("Statistics recomputed successfully",
                dailySummaryService.recompute(request.userId(), request.from(), request.to())));
    }
}
