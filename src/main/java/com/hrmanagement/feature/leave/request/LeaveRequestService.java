package com.hrmanagement.feature.leave.request;

import org.springframework.data.domain.Pageable;

import com.hrmanagement.dto.ResultPaginationDTO;
import com.hrmanagement.feature.leave.request.dto.CreateLeaveRequestRequest;
import com.hrmanagement.feature.leave.request.dto.LeaveRequestFilterRequest;
import com.hrmanagement.feature.leave.request.dto.LeaveRequestResponse;

/** Leave requests: create, list, cancel, approve, reject (ADR-005, phase 5). */
public interface LeaveRequestService {

    /** Creates a PENDING request for the caller. Past dates are allowed. */
    LeaveRequestResponse create(CreateLeaveRequestRequest request);

    /** Requests of the caller (id from the JWT only), newest first. */
    ResultPaginationDTO getMine(LeaveRequestFilterRequest filter, Pageable pageable);

    /** Requests of everyone, filtered. For HR, MANAGER and SUPER_ADMIN. */
    ResultPaginationDTO getAll(LeaveRequestFilterRequest filter, Pageable pageable);

    /** PENDING to APPROVED. Recomputes the summaries of the days already past. */
    LeaveRequestResponse approve(Long id);

    /** PENDING to REJECTED. */
    LeaveRequestResponse reject(Long id);

    /** PENDING or APPROVED to CANCELLED, by the owner or by someone allowed to decide. */
    LeaveRequestResponse cancel(Long id);
}
