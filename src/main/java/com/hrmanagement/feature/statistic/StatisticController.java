package com.hrmanagement.feature.statistic;

import com.hrmanagement.feature.statistic.summary.DailySummaryService;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;

import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.hrmanagement.config.i18n.Messages;
import com.hrmanagement.dto.ApiResponse;
import com.hrmanagement.feature.statistic.dto.AttendanceStatisticsResponse;
import com.hrmanagement.feature.statistic.dto.RecomputeRequest;
import com.hrmanagement.feature.statistic.dto.RecomputeResponse;

import java.time.YearMonth;

@RestController
@RequestMapping("/api/v1/statistics/attendance")
@Tag(name = "Statistic", description = "Attendance statistics")
public class StatisticController {

    private final DailySummaryService dailySummaryService;
    private final StatisticService statisticService;

    private final Messages messages;

    public StatisticController(DailySummaryService dailySummaryService, StatisticService statisticService, Messages messages) {
        this.messages = messages;
        this.dailySummaryService = dailySummaryService;
        this.statisticService = statisticService;
    }

    @GetMapping("/me")
    public ResponseEntity<ApiResponse<AttendanceStatisticsResponse>> getMine(
            @RequestParam(required = false) @DateTimeFormat(pattern = "yyyy-MM") YearMonth month) {
        return ResponseEntity.ok(ApiResponse.success(
                messages.get("success.statistic.get"), statisticService.getMyStatistics(month)));
    }

    @GetMapping("/users/{userId}")
    public ResponseEntity<ApiResponse<AttendanceStatisticsResponse>> getByUser(
            @PathVariable Long userId,
            @RequestParam(required = false) @DateTimeFormat(pattern = "yyyy-MM") YearMonth month) {
        return ResponseEntity.ok(ApiResponse.success(
                messages.get("success.statistic.get"), statisticService.getUserStatistics(userId, month)));
    }

    @PostMapping("/recompute")
    public ResponseEntity<ApiResponse<RecomputeResponse>> recompute(
            @Valid @RequestBody RecomputeRequest request) {
        return ResponseEntity.ok(ApiResponse.success(messages.get("success.statistic.recompute"),
                dailySummaryService.recompute(request.userId(), request.from(), request.to())));
    }
}
