package com.hrmanagement.feature.statistic.summary.job;

import com.hrmanagement.feature.statistic.summary.DailySummaryService;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * End-of-day job (ADR-005, 6.1). Time comes from app.attendance.summary-cron (default 23:55),
 * resolved in the time zone of the Clock bean. Single instance only: with several app instances
 * a distributed lock (for example ShedLock) is needed.
 */
@Component
public class DailySummaryJob {

    private static final Logger log = LoggerFactory.getLogger(DailySummaryJob.class);

    private final DailySummaryService dailySummaryService;

    public DailySummaryJob(DailySummaryService dailySummaryService) {
        this.dailySummaryService = dailySummaryService;
    }

    @Scheduled(cron = "${app.attendance.summary-cron}", zone = "#{@clock.zone.id}")
    public void run() {
        try {
            dailySummaryService.computeMissingDays();
        } catch (RuntimeException e) {
            // Never let the scheduler thread die: the next run fills the missed days
            log.error("Daily summary job failed", e);
        }
    }
}
