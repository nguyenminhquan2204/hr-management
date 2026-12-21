package com.hrmanagement.util.constant;

/** Life cycle of an overtime request. Only APPROVED requests count in the statistics. */
public enum OvertimeRequestStatusEnum {
    PENDING,
    APPROVED,
    REJECTED,
    CANCELLED
}
