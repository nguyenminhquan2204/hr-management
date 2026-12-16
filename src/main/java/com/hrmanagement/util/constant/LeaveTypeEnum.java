package com.hrmanagement.util.constant;

/** Whether a leave request takes hours from the annual balance (ADR-005, 5.2). */
public enum LeaveTypeEnum {
    /** Paid leave: taken from the balance. Hours above the balance become unpaid. */
    PAID,
    /** Unpaid leave: never touches the balance. */
    UNPAID
}
