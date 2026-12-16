package com.hrmanagement.feature.leave.balance;

import com.hrmanagement.feature.leave.entitlement.LeaveEntitlement;
import com.hrmanagement.feature.leave.entitlement.LeaveEntitlementRepository;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.hrmanagement.config.properties.LeaveProperties;
import com.hrmanagement.util.constant.LeaveEntitlementKindEnum;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class LeaveBalanceServiceImplTest {

    @Mock
    private LeaveEntitlementRepository entitlementRepository;
    @Mock
    private LeaveUsageProvider usageProvider;

    private LeaveBalanceServiceImpl service;

    @BeforeEach
    void setUp() {
        LeaveProperties properties = new LeaveProperties();
        properties.setAnnualHours(96);
        service = new LeaveBalanceServiceImpl(entitlementRepository, usageProvider, properties);
    }

    @Test
    @DisplayName("getBalance - leave left over from last year is not carried into the new year")
    void getBalance_twoYears_doNotAccumulate() {
        LeaveEntitlement grant2026 = new LeaveEntitlement();
        grant2026.setKind(LeaveEntitlementKindEnum.GRANT);
        grant2026.setHours(100);
        when(entitlementRepository.findByUserIdAndLeaveYearOrderByIdAsc(1L, 2026)).thenReturn(List.of(grant2026));
        when(entitlementRepository.findByUserIdAndLeaveYearOrderByIdAsc(1L, 2027)).thenReturn(List.of());
        when(usageProvider.paidLeaveHours(1L, 2026)).thenReturn(8.0);
        when(usageProvider.paidLeaveHours(1L, 2027)).thenReturn(0.0);

        LeaveBalance year2026 = service.getBalance(1L, 2026);
        LeaveBalance year2027 = service.getBalance(1L, 2027);

        assertThat(year2026.remainingHours()).isEqualTo(92);
        // 2027: the default 96 only, the 92 left from 2026 is gone
        assertThat(year2027.remainingHours()).isEqualTo(96);
        assertThat(year2027.defaultGrantApplied()).isTrue();
    }
}
