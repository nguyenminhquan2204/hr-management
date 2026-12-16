package com.hrmanagement.feature.leave.entitlement;

import com.hrmanagement.feature.leave.entitlement.dto.CreateLeaveEntitlementRequest;
import com.hrmanagement.feature.leave.entitlement.dto.LeaveEntitlementResponse;
import com.hrmanagement.feature.leave.entitlement.dto.LeaveLedgerResponse;

/** Annual leave ledger: add lines and read them (ADR-005, phase 4). */
public interface LeaveEntitlementService {

    /** Adds a GRANT or ADJUST line, then recomputes the user's summaries of that year up to yesterday. */
    LeaveEntitlementResponse create(CreateLeaveEntitlementRequest request);

    /** Ledger of any user. A null year means the current year. 404 when the user does not exist. */
    LeaveLedgerResponse getLedger(Long userId, Integer year);

    /** Ledger of the logged-in user (id from the JWT only). A null year means the current year. */
    LeaveLedgerResponse getMyLedger(Integer year);
}
