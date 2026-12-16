package com.hrmanagement.feature.leave.request;

import java.util.ArrayList;
import java.util.List;

import jakarta.persistence.criteria.Predicate;

import org.springframework.data.jpa.domain.PredicateSpecification;

import com.hrmanagement.feature.leave.request.dto.LeaveRequestFilterRequest;

/** Dynamic filter of the leave request list (ADR-004). */
public final class LeaveRequestSpecification {

    private LeaveRequestSpecification() {
    }

    /** The own-list: always limited to one user, plus the optional status. */
    public static PredicateSpecification<LeaveRequest> build(LeaveRequestFilterRequest filter, Long forcedUserId) {
        return (from, cb) -> {
            List<Predicate> predicates = new ArrayList<>();
            Long userId = forcedUserId != null ? forcedUserId : filter.userId();
            if (userId != null) {
                predicates.add(cb.equal(from.get("user").get("id"), userId));
            }
            if (filter.status() != null) {
                predicates.add(cb.equal(from.get("status"), filter.status()));
            }
            if (filter.month() != null) {
                // The request touches the month: it starts before the month ends and ends after it starts
                predicates.add(cb.lessThanOrEqualTo(from.get("fromDate"), filter.month().atEndOfMonth()));
                predicates.add(cb.greaterThanOrEqualTo(from.get("toDate"), filter.month().atDay(1)));
            }
            return cb.and(predicates.toArray(new Predicate[0]));
        };
    }
}
