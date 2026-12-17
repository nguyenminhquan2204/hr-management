package com.hrmanagement.feature.leave.entitlement;

import com.hrmanagement.feature.leave.balance.LeaveBalanceService;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.hrmanagement.exception.InvalidRequestException;
import com.hrmanagement.exception.LocalizedMessage;
import com.hrmanagement.exception.ResourceNotFoundException;
import com.hrmanagement.feature.leave.entitlement.dto.CreateLeaveEntitlementRequest;
import com.hrmanagement.feature.leave.entitlement.dto.LeaveEntitlementResponse;
import com.hrmanagement.feature.leave.entitlement.dto.LeaveLedgerResponse;
import com.hrmanagement.feature.statistic.summary.RecomputeService;
import com.hrmanagement.feature.user.User;
import com.hrmanagement.feature.user.UserRepository;
import com.hrmanagement.security.SecurityUtil;
import com.hrmanagement.util.constant.LeaveEntitlementKindEnum;

import java.time.Clock;
import java.time.LocalDate;
import java.util.List;

@Service
public class LeaveEntitlementServiceImpl implements LeaveEntitlementService {

    private static final int MIN_YEAR = 2000;
    private static final int MAX_YEAR = 2100;

    private final LeaveEntitlementRepository entitlementRepository;
    private final LeaveBalanceService leaveBalanceService;
    private final UserRepository userRepository;
    private final RecomputeService recomputeService;
    private final Clock clock;

    public LeaveEntitlementServiceImpl(LeaveEntitlementRepository entitlementRepository,
            LeaveBalanceService leaveBalanceService, UserRepository userRepository,
            RecomputeService recomputeService, Clock clock) {
        this.entitlementRepository = entitlementRepository;
        this.leaveBalanceService = leaveBalanceService;
        this.userRepository = userRepository;
        this.recomputeService = recomputeService;
        this.clock = clock;
    }

    @Override
    @Transactional
    public LeaveEntitlementResponse create(CreateLeaveEntitlementRequest request) {
        validateByKind(request);
        User user = userRepository.findById(request.userId())
                .orElseThrow(() -> new ResourceNotFoundException("User", "id", request.userId()));

        LeaveEntitlement entitlement = new LeaveEntitlement();
        entitlement.setUser(user);
        entitlement.setLeaveYear(request.year());
        entitlement.setKind(request.kind());
        entitlement.setHours(request.hours());
        entitlement.setNote(request.note() == null || request.note().isBlank() ? null : request.note().trim());
        LeaveEntitlement saved = entitlementRepository.save(entitlement);

        // A new line changes how leave is taken for the whole year (ADR-005, 6.3). Today and later are
        // left to the end-of-day job. Until the leave request phase, this does not change any number.
        recomputeService.recomputePast(user.getId(), LocalDate.of(request.year(), 1, 1),
                LocalDate.of(request.year(), 12, 31));
        return LeaveEntitlementResponse.fromEntity(saved);
    }

    @Override
    @Transactional(readOnly = true)
    public LeaveLedgerResponse getLedger(Long userId, Integer year) {
        int target = resolveYear(year);
        if (!userRepository.existsById(userId)) {
            throw new ResourceNotFoundException("User", "id", userId);
        }
        List<LeaveEntitlementResponse> entries = entitlementRepository
                .findByUserIdAndLeaveYearOrderByIdAsc(userId, target).stream()
                .map(LeaveEntitlementResponse::fromEntity)
                .toList();
        return LeaveLedgerResponse.of(leaveBalanceService.getBalance(userId, target), entries);
    }

    @Override
    @Transactional(readOnly = true)
    public LeaveLedgerResponse getMyLedger(Integer year) {
        // The id comes from the JWT only, never from the client
        Long userId = SecurityUtil.getCurrentUserId()
                .orElseThrow(() -> new InvalidRequestException(LocalizedMessage.of("error.auth.userId.missing")));
        return getLedger(userId, year);
    }

    // Rules that depend on the kind: the bean validation on the record cannot express them
    private void validateByKind(CreateLeaveEntitlementRequest request) {
        double hours = request.hours();
        if (request.kind() == LeaveEntitlementKindEnum.GRANT) {
            if (hours <= 0) {
                throw new InvalidRequestException(LocalizedMessage.of("error.entitlement.grant.positive"));
            }
            return;
        }
        if (hours == 0) {
            throw new InvalidRequestException(LocalizedMessage.of("error.entitlement.adjust.nonZero"));
        }
        if (request.note() == null || request.note().isBlank()) {
            throw new InvalidRequestException(LocalizedMessage.of("error.entitlement.adjust.noteRequired"));
        }
    }

    private int resolveYear(Integer year) {
        int target = year != null ? year : LocalDate.now(clock).getYear();
        if (target < MIN_YEAR || target > MAX_YEAR) {
            throw new InvalidRequestException(LocalizedMessage.of("error.entitlement.year.range",
                    String.valueOf(MIN_YEAR), String.valueOf(MAX_YEAR)));
        }
        return target;
    }
}
