package com.hrmanagement.config;

import java.time.LocalTime;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

/** Attendance rules. Bound from app.attendance.* in application.yml. */
@Component
@ConfigurationProperties(prefix = "app.attendance")
public class AttendanceProperties {

    /** Check-in after this time is marked LATE. */
    private LocalTime workStartTime = LocalTime.of(9, 0);

    /** Shared secret for check-in / check-out (X-API-Key header). Empty = endpoints disabled. */
    private String apiKey = "";

    public String getApiKey() {
        return apiKey;
    }

    public void setApiKey(String apiKey) {
        this.apiKey = apiKey;
    }

    public LocalTime getWorkStartTime() {
        return workStartTime;
    }

    public void setWorkStartTime(LocalTime workStartTime) {
        this.workStartTime = workStartTime;
    }
}
