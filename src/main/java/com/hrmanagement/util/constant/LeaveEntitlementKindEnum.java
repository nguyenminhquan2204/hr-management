package com.hrmanagement.util.constant;

/** Kind of a leave ledger line (ADR-005, 5.3). */
public enum LeaveEntitlementKindEnum {
    /** Annual leave given to a user for a year. Always a positive number of hours. */
    GRANT,
    /** Manual correction. Can be negative. A note is required. */
    ADJUST
}
