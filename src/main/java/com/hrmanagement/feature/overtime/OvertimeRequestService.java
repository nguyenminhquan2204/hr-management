package com.hrmanagement.feature.overtime;

import org.springframework.data.domain.Pageable;

import com.hrmanagement.dto.ResultPaginationDTO;
import com.hrmanagement.feature.overtime.dto.CreateOvertimeRequestRequest;
import com.hrmanagement.feature.overtime.dto.OvertimeRequestFilterRequest;
import com.hrmanagement.feature.overtime.dto.OvertimeRequestResponse;

/** Overtime requests: create, list, cancel, approve, reject (ADR-005, phase 6). */
public interface OvertimeRequestService {

    /** Creates a PENDING request for the caller. Past days are allowed. */
    OvertimeRequestResponse create(CreateOvertimeRequestRequest request);

    /** Requests of the caller (id from the JWT only), newest first. */
    ResultPaginationDTO getMine(OvertimeRequestFilterRequest filter, Pageable pageable);

    /** Requests of everyone, filtered. For HR, MANAGER and SUPER_ADMIN. */
    ResultPaginationDTO getAll(OvertimeRequestFilterRequest filter, Pageable pageable);

    /** PENDING to APPROVED. Recomputes the summary of the day when it is already past. */
    OvertimeRequestResponse approve(Long id);

    /** PENDING to REJECTED. */
    OvertimeRequestResponse reject(Long id);

    /** PENDING or APPROVED to CANCELLED, by the owner or by someone allowed to decide. */
    OvertimeRequestResponse cancel(Long id);
}
