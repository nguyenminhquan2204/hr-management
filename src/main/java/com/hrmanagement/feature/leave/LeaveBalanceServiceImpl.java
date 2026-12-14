package com.hrmanagement.feature.leave;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.hrmanagement.config.properties.LeaveProperties;

@Service
@Transactional(readOnly = true)
public class LeaveBalanceServiceImpl implements LeaveBalanceService {

    private final LeaveEntitlementRepository entitlementRepository;
    private final LeaveUsageProvider usageProvider;
    private final LeaveProperties leaveProperties;

    public LeaveBalanceServiceImpl(LeaveEntitlementRepository entitlementRepository,
            LeaveUsageProvider usageProvider, LeaveProperties leaveProperties) {
        this.entitlementRepository = entitlementRepository;
        this.usageProvider = usageProvider;
        this.leaveProperties = leaveProperties;
    }

    @Override
    public LeaveBalance getBalance(Long userId, int year) {
        return LeaveBalance.calculate(
                userId,
                year,
                entitlementRepository.findByUserIdAndLeaveYearOrderByIdAsc(userId, year),
                leaveProperties.getAnnualHours(),
                usageProvider.paidLeaveHours(userId, year));
    }
}
