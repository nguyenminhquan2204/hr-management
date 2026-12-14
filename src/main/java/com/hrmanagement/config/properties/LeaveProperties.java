package com.hrmanagement.config.properties;

import org.springframework.beans.factory.InitializingBean;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

/** Leave rules. Bound from app.leave.* in application.yml (ADR-005, phase 0). All values are in hours. */
@Component
@ConfigurationProperties(prefix = "app.leave")
public class LeaveProperties implements InitializingBean {

    /** Default annual leave in hours (12 days x 8 hours). */
    private double annualHours = 96;

    /** Leave and overtime requests must be a multiple of this many hours (0.5 = 30 minutes). */
    private double hourStep = 0.5;

    /** Fails fast when the leave config is wrong. Runs once after binding. */
    @Override
    public void afterPropertiesSet() {
        validate();
    }

    /** Throws IllegalStateException with a clear message when the config is invalid. */
    public void validate() {
        if (annualHours < 0) {
            throw new IllegalStateException("app.leave.annual-hours must not be negative");
        }
        if (hourStep <= 0) {
            throw new IllegalStateException("app.leave.hour-step must be greater than 0");
        }
    }

    public double getAnnualHours() {
        return annualHours;
    }

    public void setAnnualHours(double annualHours) {
        this.annualHours = annualHours;
    }

    public double getHourStep() {
        return hourStep;
    }

    public void setHourStep(double hourStep) {
        this.hourStep = hourStep;
    }
}
