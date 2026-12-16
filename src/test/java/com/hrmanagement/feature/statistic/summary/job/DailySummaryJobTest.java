package com.hrmanagement.feature.statistic.summary.job;

import com.hrmanagement.feature.statistic.summary.DailySummaryService;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class DailySummaryJobTest {

    @Mock
    private DailySummaryService dailySummaryService;

    @InjectMocks
    private DailySummaryJob job;

    @Test
    @DisplayName("run - calls computeMissingDays once")
    void run_callsService() {
        job.run();

        verify(dailySummaryService).computeMissingDays();
    }

    @Test
    @DisplayName("run - an error is logged and does not escape (the scheduler thread must survive)")
    void run_serviceFails_doesNotThrow() {
        when(dailySummaryService.computeMissingDays()).thenThrow(new IllegalStateException("boom"));

        assertThatCode(job::run).doesNotThrowAnyException();
    }
}
