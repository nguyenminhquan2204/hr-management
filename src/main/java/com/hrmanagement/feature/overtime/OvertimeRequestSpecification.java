package com.hrmanagement.feature.overtime;

import java.util.ArrayList;
import java.util.List;

import jakarta.persistence.criteria.Predicate;

import org.springframework.data.jpa.domain.PredicateSpecification;

import com.hrmanagement.feature.overtime.dto.OvertimeRequestFilterRequest;

/** Dynamic filter of the overtime request list (ADR-004). */
public final class OvertimeRequestSpecification {

    private OvertimeRequestSpecification() {
    }

    /** {@code forcedUserId} limits the list to one user (the own-list), whatever the filter says. */
    public static PredicateSpecification<OvertimeRequest> build(OvertimeRequestFilterRequest filter,
            Long forcedUserId) {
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
                predicates.add(cb.between(from.get("workDate"),
                        filter.month().atDay(1), filter.month().atEndOfMonth()));
            }
            return cb.and(predicates.toArray(new Predicate[0]));
        };
    }
}
