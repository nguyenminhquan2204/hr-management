package com.hrmanagement.feature.statistic.summary;

import com.hrmanagement.feature.statistic.summary.job.DailySummaryBatchProcessor;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;

import com.hrmanagement.exception.InvalidRequestException;
import com.hrmanagement.exception.LocalizedMessage;
import com.hrmanagement.exception.ResourceNotFoundException;
import com.hrmanagement.feature.holiday.calendar.WorkCalendar;
import com.hrmanagement.feature.statistic.dto.RecomputeResponse;
import com.hrmanagement.feature.user.User;
import com.hrmanagement.feature.user.UserRepository;
import com.hrmanagement.util.constant.DayTypeEnum;

import java.time.Clock;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Map;

@Service
public class DailySummaryServiceImpl implements DailySummaryService, RecomputeService {

    private static final Logger log = LoggerFactory.getLogger(DailySummaryServiceImpl.class);

    /** Users per transaction. */
    static final int BATCH_SIZE = 200;

    /** Longest range one recompute call accepts. */
    static final int MAX_RANGE_DAYS = 366;

    private final UserRepository userRepository;
    private final AttendanceDailySummaryRepository summaryRepository;
    private final WorkCalendar workCalendar;
    private final DailySummaryBatchProcessor batchProcessor;
    private final Clock clock;

    public DailySummaryServiceImpl(UserRepository userRepository,
            AttendanceDailySummaryRepository summaryRepository,
            WorkCalendar workCalendar,
            DailySummaryBatchProcessor batchProcessor,
            Clock clock) {
        this.userRepository = userRepository;
        this.summaryRepository = summaryRepository;
        this.workCalendar = workCalendar;
        this.batchProcessor = batchProcessor;
        this.clock = clock;
    }

    @Override
    public RecomputeResponse recompute(Long userId, LocalDate from, LocalDate to) {
        validateRange(from, to);
        return computeRange(userId, from, to);
    }

    @Override
    public RecomputeResponse computeMissingDays() {
        long startedAt = System.nanoTime();
        LocalDate today = LocalDate.now(clock);
        LocalDate lastDone = summaryRepository.findLastWorkDate();
        LocalDate from = lastDone == null ? today : lastDone.plusDays(1);
        if (from.isAfter(today)) {
            from = today; // already done today: run again, same result
        }
        RecomputeResponse result = computeRange(null, from, today);
        log.info("Daily summary done: from={}, to={}, users={}, failed={}, summaries={}, ms={}",
                from, today, result.processedUsers(), result.failedUsers(), result.summaries(),
                (System.nanoTime() - startedAt) / 1_000_000);
        return result;
    }

    @Override
    public void recomputeIfPast(Long userId, LocalDate date) {
        if (date.isBefore(LocalDate.now(clock))) {
            computeRange(userId, date, date);
        }
    }

    @Override
    public void recomputePast(Long userId, LocalDate from, LocalDate to) {
        LocalDate yesterday = LocalDate.now(clock).minusDays(1);
        LocalDate end = to.isAfter(yesterday) ? yesterday : to;
        if (from.isAfter(end)) {
            return;
        }
        computeRange(userId, from, end);
    }

    private RecomputeResponse computeRange(Long userId, LocalDate from, LocalDate to) {
        // One holiday query for the whole range
        Map<LocalDate, DayTypeEnum> dayTypes = workCalendar.dayTypesBetween(from, to);
        if (userId != null) {
            User user = userRepository.findById(userId)
                    .orElseThrow(() -> new ResourceNotFoundException("User", "id", userId));
            return processWithRetry(List.of(user), from, to, dayTypes);
        }
        RecomputeResponse total = RecomputeResponse.empty();
        int pageNumber = 0;
        Page<User> page;
        do {
            page = userRepository.findAll(PageRequest.of(pageNumber++, BATCH_SIZE, Sort.by("id")));
            total = total.plus(processWithRetry(page.getContent(), from, to, dayTypes));
        } while (page.hasNext());
        return total;
    }

    // A database error fails the whole batch: retry user by user so one bad user does not hide the others
    private RecomputeResponse processWithRetry(List<User> users, LocalDate from, LocalDate to,
            Map<LocalDate, DayTypeEnum> dayTypes) {
        if (users.isEmpty()) {
            return RecomputeResponse.empty();
        }
        try {
            return batchProcessor.process(users, from, to, dayTypes);
        } catch (RuntimeException e) {
            if (users.size() == 1) {
                log.error("Daily summary failed for userId={}", users.get(0).getId(), e);
                return new RecomputeResponse(0, 1, 0);
            }
            log.warn("Batch of {} users failed, retrying one by one", users.size());
            RecomputeResponse total = RecomputeResponse.empty();
            for (User user : users) {
                total = total.plus(processWithRetry(List.of(user), from, to, dayTypes));
            }
            return total;
        }
    }

    private void validateRange(LocalDate from, LocalDate to) {
        if (from.isAfter(to)) {
            throw new InvalidRequestException(LocalizedMessage.of("error.range.fromAfterTo"));
        }
        // Today is left to the end-of-day job, so the "newest summary" marker stays correct
        if (!to.isBefore(LocalDate.now(clock))) {
            throw new InvalidRequestException(LocalizedMessage.of("error.range.toNotPast"));
        }
        if (ChronoUnit.DAYS.between(from, to) + 1 > MAX_RANGE_DAYS) {
            throw new InvalidRequestException(LocalizedMessage.of("error.range.tooLong", String.valueOf(MAX_RANGE_DAYS)));
        }
    }
}
