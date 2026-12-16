package com.hrmanagement.feature.leave.request;

import com.hrmanagement.feature.leave.calc.LeaveSpan;

import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Component
public class LeaveRequestQueryImpl implements LeaveRequestQuery {

    private final LeaveRequestRepository leaveRequestRepository;

    public LeaveRequestQueryImpl(LeaveRequestRepository leaveRequestRepository) {
        this.leaveRequestRepository = leaveRequestRepository;
    }

    @Override
    @Transactional(readOnly = true)
    public Map<Long, List<LeaveSpan>> approvedSpans(Collection<Long> userIds, LocalDate from, LocalDate to) {
        Map<Long, List<LeaveSpan>> result = new HashMap<>();
        if (userIds.isEmpty()) {
            return result;
        }
        for (LeaveRequest request : leaveRequestRepository.findApprovedTouching(userIds, from, to)) {
            result.computeIfAbsent(request.getUser().getId(), id -> new ArrayList<>())
                    .add(request.toSpan());
        }
        return result;
    }

    @Override
    @Transactional(readOnly = true)
    public long countApprovedCreatedBetween(Long userId, Instant from, Instant to) {
        return leaveRequestRepository.countApprovedCreatedBetween(userId, from, to);
    }
}
