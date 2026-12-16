package com.hrmanagement.feature.leave.entitlement;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface LeaveEntitlementRepository extends JpaRepository<LeaveEntitlement, Long> {

    /** All ledger lines of one user in one year, oldest first. A year has few lines. */
    List<LeaveEntitlement> findByUserIdAndLeaveYearOrderByIdAsc(Long userId, int leaveYear);
}
