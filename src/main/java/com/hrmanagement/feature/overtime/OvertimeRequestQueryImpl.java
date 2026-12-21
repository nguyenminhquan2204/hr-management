package com.hrmanagement.feature.overtime;

import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.Collection;
import java.util.HashMap;
import java.util.Map;

@Component
public class OvertimeRequestQueryImpl implements OvertimeRequestQuery {

    private final OvertimeRequestRepository overtimeRequestRepository;

    public OvertimeRequestQueryImpl(OvertimeRequestRepository overtimeRequestRepository) {
        this.overtimeRequestRepository = overtimeRequestRepository;
    }

    @Override
    @Transactional(readOnly = true)
    public Map<Long, Map<LocalDate, Double>> approvedHoursByDay(Collection<Long> userIds, LocalDate from,
            LocalDate to) {
        Map<Long, Map<LocalDate, Double>> result = new HashMap<>();
        if (userIds.isEmpty()) {
            return result;
        }
        for (OvertimeRequest request : overtimeRequestRepository.findApprovedBetween(userIds, from, to)) {
            result.computeIfAbsent(request.getUser().getId(), id -> new HashMap<>())
                    .merge(request.getWorkDate(), request.hours(), Double::sum);
        }
        return result;
    }
}
