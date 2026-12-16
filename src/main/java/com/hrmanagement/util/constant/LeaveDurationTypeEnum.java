package com.hrmanagement.util.constant;

/** How a leave request is written (ADR-005, 5.2). */
public enum LeaveDurationTypeEnum {
    /** Whole working days from from_date to to_date. */
    FULL_DAY,
    /** Half of one working day, morning or afternoon. */
    HALF_DAY,
    /** From a date and time to a date and time. The system counts the hours. */
    RANGE
}
