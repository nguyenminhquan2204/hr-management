package com.hrmanagement.config.properties;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.time.DayOfWeek;
import java.time.LocalTime;
import java.util.Set;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.context.annotation.Configuration;

/** Phase 0 of ADR-005: default values, startup validation, and binding of env-style values. */
class AttendancePropertiesTest {

    @Configuration
    @EnableConfigurationProperties({AttendanceProperties.class, LeaveProperties.class})
    static class TestConfig {
        @org.springframework.context.annotation.Bean
        DayOfWeekConverter dayOfWeekConverter() {
            return new DayOfWeekConverter();
        }
    }

    private final ApplicationContextRunner runner = new ApplicationContextRunner()
            .withUserConfiguration(TestConfig.class);

    @Test
    @DisplayName("Defaults match ADR-005: 09:00-18:00, break 12:00-13:00, Mon-Fri, 8 hours")
    void defaults_areCorrect() {
        AttendanceProperties props = new AttendanceProperties();

        assertThat(props.getWorkStartTime()).isEqualTo(LocalTime.of(9, 0));
        assertThat(props.getWorkEndTime()).isEqualTo(LocalTime.of(18, 0));
        assertThat(props.getBreakStartTime()).isEqualTo(LocalTime.of(12, 0));
        assertThat(props.getBreakEndTime()).isEqualTo(LocalTime.of(13, 0));
        assertThat(props.getWorkingDays()).containsExactlyInAnyOrder(
                DayOfWeek.MONDAY, DayOfWeek.TUESDAY, DayOfWeek.WEDNESDAY, DayOfWeek.THURSDAY, DayOfWeek.FRIDAY);
        assertThat(props.getSummaryCron()).isEqualTo("0 55 23 * * *");
        assertThat(props.standardHours()).isEqualTo(8.0);
        assertDoesNotThrow(props::validate);
    }

    @Test
    @DisplayName("standardHours follows custom shift and break")
    void standardHours_customShift() {
        AttendanceProperties props = new AttendanceProperties();
        props.setWorkStartTime(LocalTime.of(8, 30));
        props.setWorkEndTime(LocalTime.of(17, 30));
        props.setBreakStartTime(LocalTime.of(12, 0));
        props.setBreakEndTime(LocalTime.of(12, 30));

        assertThat(props.standardHours()).isEqualTo(8.5);
    }

    @Test
    @DisplayName("validate rejects wrong time order")
    void validate_wrongOrder_throws() {
        AttendanceProperties props = new AttendanceProperties();
        props.setBreakStartTime(LocalTime.of(13, 0));
        props.setBreakEndTime(LocalTime.of(12, 0));

        assertThrows(IllegalStateException.class, props::validate);
    }

    @Test
    @DisplayName("validate rejects equal times (strict order)")
    void validate_equalTimes_throws() {
        AttendanceProperties props = new AttendanceProperties();
        props.setBreakEndTime(LocalTime.of(12, 0));

        assertThrows(IllegalStateException.class, props::validate);
    }

    @Test
    @DisplayName("validate rejects break outside the shift")
    void validate_breakOutsideShift_throws() {
        AttendanceProperties props = new AttendanceProperties();
        props.setBreakEndTime(LocalTime.of(19, 0));

        assertThrows(IllegalStateException.class, props::validate);
    }

    @Test
    @DisplayName("validate rejects empty working days")
    void validate_emptyWorkingDays_throws() {
        AttendanceProperties props = new AttendanceProperties();
        props.setWorkingDays(Set.of());

        assertThrows(IllegalStateException.class, props::validate);
    }

    @Test
    @DisplayName("validate rejects invalid cron")
    void validate_invalidCron_throws() {
        AttendanceProperties props = new AttendanceProperties();
        props.setSummaryCron("not a cron");

        assertThrows(IllegalStateException.class, props::validate);
    }

    @Test
    @DisplayName("LeaveProperties defaults are 96 hours and 0.5 step")
    void leaveDefaults_areCorrect() {
        LeaveProperties props = new LeaveProperties();

        assertThat(props.getAnnualHours()).isEqualTo(96.0);
        assertThat(props.getHourStep()).isEqualTo(0.5);
        assertDoesNotThrow(props::validate);
    }

    @Test
    @DisplayName("LeaveProperties rejects hourStep <= 0")
    void leaveValidate_zeroStep_throws() {
        LeaveProperties props = new LeaveProperties();
        props.setHourStep(0);

        assertThrows(IllegalStateException.class, props::validate);
    }

    @Test
    @DisplayName("LeaveProperties rejects negative annual hours")
    void leaveValidate_negativeAnnual_throws() {
        LeaveProperties props = new LeaveProperties();
        props.setAnnualHours(-1);

        assertThrows(IllegalStateException.class, props::validate);
    }

    @Test
    @DisplayName("Context starts with default config")
    void context_defaultConfig_starts() {
        runner.run(context -> assertThat(context).hasNotFailed());
    }

    @Test
    @DisplayName("Context binds short day names and custom values")
    void context_bindsValues() {
        runner.withPropertyValues(
                        "app.attendance.working-days=MON,TUE,WED,THU,FRI,SAT",
                        "app.attendance.work-end-time=17:30",
                        "app.leave.hour-step=0.25")
                .run(context -> {
                    assertThat(context).hasNotFailed();
                    AttendanceProperties props = context.getBean(AttendanceProperties.class);
                    assertThat(props.getWorkingDays()).contains(DayOfWeek.SATURDAY).hasSize(6);
                    assertThat(props.getWorkEndTime()).isEqualTo(LocalTime.of(17, 30));
                    assertThat(context.getBean(LeaveProperties.class).getHourStep()).isEqualTo(0.25);
                });
    }

    @Test
    @DisplayName("Context fails to start when time order is wrong")
    void context_wrongOrder_failsToStart() {
        runner.withPropertyValues("app.attendance.work-end-time=11:00")
                .run(context -> assertThat(context).hasFailed());
    }

    @Test
    @DisplayName("Context fails to start when a day name is invalid")
    void context_invalidDay_failsToStart() {
        runner.withPropertyValues("app.attendance.working-days=MON,XYZ")
                .run(context -> assertThat(context).hasFailed());
    }

    @Test
    @DisplayName("Context fails to start when hour-step is 0")
    void context_zeroStep_failsToStart() {
        runner.withPropertyValues("app.leave.hour-step=0")
                .run(context -> assertThat(context).hasFailed());
    }
}
