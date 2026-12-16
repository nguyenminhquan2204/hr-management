package com.hrmanagement.feature.leave.calc;

import java.time.LocalTime;

/** A part of one day, from start to end. Used to find two leave requests that overlap. */
public record TimeSlot(LocalTime start, LocalTime end) {

    /** True when the two slots share some time. Touching ends (12:00 and 12:00) do not overlap. */
    public boolean overlaps(TimeSlot other) {
        return start.isBefore(other.end) && other.start.isBefore(end);
    }
}
