package com.hrmanagement.feature.leave.balance;

import com.hrmanagement.feature.leave.entitlement.LeaveEntitlement;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import com.hrmanagement.util.constant.LeaveEntitlementKindEnum;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/** Pure balance calculation (ADR-005, 3.7): no Spring, no database. */
class LeaveBalanceTest {

    private static final double DEFAULT_HOURS = 96;

    private static LeaveEntitlement line(LeaveEntitlementKindEnum kind, double hours) {
        LeaveEntitlement line = new LeaveEntitlement();
        line.setKind(kind);
        line.setHours(hours);
        return line;
    }

    @Test
    @DisplayName("calculate - no GRANT line: the default annual hours are used")
    void calculate_noGrant_usesDefault() {
        LeaveBalance balance = LeaveBalance.calculate(1L, 2026, List.of(), DEFAULT_HOURS, 0);

        assertThat(balance.grantedHours()).isEqualTo(96);
        assertThat(balance.defaultGrantApplied()).isTrue();
        assertThat(balance.remainingHours()).isEqualTo(96);
    }

    @Test
    @DisplayName("calculate - a GRANT line replaces the default, it is not added to it")
    void calculate_withGrant_replacesDefault() {
        LeaveBalance balance = LeaveBalance.calculate(1L, 2026,
                List.of(line(LeaveEntitlementKindEnum.GRANT, 120)), DEFAULT_HOURS, 0);

        assertThat(balance.grantedHours()).isEqualTo(120);
        assertThat(balance.defaultGrantApplied()).isFalse();
        assertThat(balance.remainingHours()).isEqualTo(120);
    }

    @Test
    @DisplayName("calculate - several GRANT lines are added together")
    void calculate_severalGrants_sum() {
        LeaveBalance balance = LeaveBalance.calculate(1L, 2026, List.of(
                line(LeaveEntitlementKindEnum.GRANT, 96), line(LeaveEntitlementKindEnum.GRANT, 8)),
                DEFAULT_HOURS, 0);

        assertThat(balance.grantedHours()).isEqualTo(104);
    }

    @Test
    @DisplayName("calculate - ADJUST without GRANT still uses the default and adds the adjustment")
    void calculate_adjustOnly_addsToDefault() {
        LeaveBalance balance = LeaveBalance.calculate(1L, 2026,
                List.of(line(LeaveEntitlementKindEnum.ADJUST, 16)), DEFAULT_HOURS, 0);

        assertThat(balance.grantedHours()).isEqualTo(96);
        assertThat(balance.adjustedHours()).isEqualTo(16);
        assertThat(balance.remainingHours()).isEqualTo(112);
    }

    @Test
    @DisplayName("calculate - negative ADJUST lowers the balance, and can make it negative")
    void calculate_negativeAdjust_lowersBalance() {
        LeaveBalance balance = LeaveBalance.calculate(1L, 2026,
                List.of(line(LeaveEntitlementKindEnum.ADJUST, -40)), 30, 0);

        assertThat(balance.adjustedHours()).isEqualTo(-40);
        assertThat(balance.remainingHours()).isEqualTo(-10);
    }

    @Test
    @DisplayName("calculate - used hours are subtracted")
    void calculate_used_subtracted() {
        LeaveBalance balance = LeaveBalance.calculate(1L, 2026, List.of(
                line(LeaveEntitlementKindEnum.GRANT, 100), line(LeaveEntitlementKindEnum.ADJUST, -4)),
                DEFAULT_HOURS, 12.5);

        assertThat(balance.usedHours()).isEqualTo(12.5);
        assertThat(balance.remainingHours()).isEqualTo(83.5);
    }

    @Test
    @DisplayName("calculate - floating point noise is rounded away")
    void calculate_rounding() {
        LeaveBalance balance = LeaveBalance.calculate(1L, 2026, List.of(), DEFAULT_HOURS, 0.1 + 0.2);

        assertThat(balance.usedHours()).isEqualTo(0.3);
        assertThat(balance.remainingHours()).isEqualTo(95.7);
    }
}
