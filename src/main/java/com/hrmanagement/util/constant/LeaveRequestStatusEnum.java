package com.hrmanagement.util.constant;

/** Life cycle of a leave request. Only APPROVED requests count in the statistics. */
public enum LeaveRequestStatusEnum {
    PENDING,
    APPROVED,
    REJECTED,
    CANCELLED
}
