package com.hrmanagement.feature.leave.entitlement;

import com.hrmanagement.feature.leave.balance.LeaveBalance;
import com.hrmanagement.feature.leave.balance.LeaveBalanceService;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.core.context.SecurityContextHolder;

import com.hrmanagement.common.TestDataFactory;
import com.hrmanagement.exception.InvalidRequestException;
import com.hrmanagement.exception.ResourceNotFoundException;
import com.hrmanagement.feature.leave.entitlement.dto.CreateLeaveEntitlementRequest;
import com.hrmanagement.feature.leave.entitlement.dto.LeaveEntitlementResponse;
import com.hrmanagement.feature.leave.entitlement.dto.LeaveLedgerResponse;
import com.hrmanagement.feature.statistic.summary.RecomputeService;
import com.hrmanagement.feature.user.User;
import com.hrmanagement.feature.user.UserRepository;
import com.hrmanagement.util.constant.LeaveEntitlementKindEnum;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class LeaveEntitlementServiceImplTest {

    @Mock
    private LeaveEntitlementRepository entitlementRepository;
    @Mock
    private LeaveBalanceService leaveBalanceService;
    @Mock
    private UserRepository userRepository;
    @Mock
    private RecomputeService recomputeService;

    private LeaveEntitlementServiceImpl service;

    @BeforeEach
    void setUp() {
        Clock clock = Clock.fixed(Instant.parse("2026-12-15T16:00:00Z"), ZoneOffset.UTC);
        service = new LeaveEntitlementServiceImpl(entitlementRepository, leaveBalanceService,
                userRepository, recomputeService, clock);
    }

    @AfterEach
    void clearSecurityContext() {
        SecurityContextHolder.clearContext();
    }

    private static User user(long id) {
        User user = new User();
        user.setId(id);
        return user;
    }

    private static CreateLeaveEntitlementRequest request(LeaveEntitlementKindEnum kind, double hours, String note) {
        return new CreateLeaveEntitlementRequest(5L, 2026, kind, hours, note);
    }

    // ========== create ==========

    @Test
    @DisplayName("create GRANT - saves the line and recomputes 01-01 to 12-31 of that year")
    void create_grant_savesAndRecomputes() {
        when(userRepository.findById(5L)).thenReturn(Optional.of(user(5L)));
        when(entitlementRepository.save(any(LeaveEntitlement.class))).thenAnswer(call -> call.getArgument(0));

        LeaveEntitlementResponse response = service.create(request(LeaveEntitlementKindEnum.GRANT, 120, null));

        assertThat(response.userId()).isEqualTo(5L);
        assertThat(response.kind()).isEqualTo(LeaveEntitlementKindEnum.GRANT);
        assertThat(response.hours()).isEqualTo(120);
        assertThat(response.note()).isNull();
        verify(recomputeService).recomputePast(5L, LocalDate.of(2026, 1, 1), LocalDate.of(2026, 12, 31));
    }

    @Test
    @DisplayName("create ADJUST - negative hours with a note are accepted, the note is trimmed")
    void create_negativeAdjust_accepted() {
        when(userRepository.findById(5L)).thenReturn(Optional.of(user(5L)));
        when(entitlementRepository.save(any(LeaveEntitlement.class))).thenAnswer(call -> call.getArgument(0));

        service.create(request(LeaveEntitlementKindEnum.ADJUST, -8, "  Took a day off in paper  "));

        ArgumentCaptor<LeaveEntitlement> saved = ArgumentCaptor.forClass(LeaveEntitlement.class);
        verify(entitlementRepository).save(saved.capture());
        assertThat(saved.getValue().getHours()).isEqualTo(-8);
        assertThat(saved.getValue().getNote()).isEqualTo("Took a day off in paper");
    }

    @Test
    @DisplayName("create ADJUST - missing or blank note is rejected")
    void create_adjustWithoutNote_throws() {
        assertThatThrownBy(() -> service.create(request(LeaveEntitlementKindEnum.ADJUST, 4, null)))
                .isInstanceOf(InvalidRequestException.class).hasFieldOrPropertyWithValue("messageKey", "error.entitlement.adjust.noteRequired");
        assertThatThrownBy(() -> service.create(request(LeaveEntitlementKindEnum.ADJUST, 4, "   ")))
                .isInstanceOf(InvalidRequestException.class);
        verify(entitlementRepository, never()).save(any());
        verifyNoInteractions(recomputeService);
    }

    @Test
    @DisplayName("create ADJUST - zero hours is rejected")
    void create_adjustZero_throws() {
        assertThatThrownBy(() -> service.create(request(LeaveEntitlementKindEnum.ADJUST, 0, "note")))
                .isInstanceOf(InvalidRequestException.class);
    }

    @Test
    @DisplayName("create GRANT - zero or negative hours is rejected")
    void create_grantNotPositive_throws() {
        assertThatThrownBy(() -> service.create(request(LeaveEntitlementKindEnum.GRANT, 0, null)))
                .isInstanceOf(InvalidRequestException.class);
        assertThatThrownBy(() -> service.create(request(LeaveEntitlementKindEnum.GRANT, -8, null)))
                .isInstanceOf(InvalidRequestException.class);
    }

    @Test
    @DisplayName("create - unknown user throws ResourceNotFoundException and nothing is saved")
    void create_userNotFound_throws() {
        when(userRepository.findById(5L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.create(request(LeaveEntitlementKindEnum.GRANT, 96, null)))
                .isInstanceOf(ResourceNotFoundException.class);
        verify(entitlementRepository, never()).save(any());
        verifyNoInteractions(recomputeService);
    }

    // ========== ledger ==========

    @Test
    @DisplayName("getLedger - no year means the current year of the clock")
    void getLedger_noYear_usesCurrentYear() {
        when(userRepository.existsById(5L)).thenReturn(true);
        when(entitlementRepository.findByUserIdAndLeaveYearOrderByIdAsc(5L, 2026)).thenReturn(List.of());
        when(leaveBalanceService.getBalance(5L, 2026))
                .thenReturn(new LeaveBalance(5L, 2026, 96, 0, 0, 96, true));

        LeaveLedgerResponse ledger = service.getLedger(5L, null);

        assertThat(ledger.year()).isEqualTo(2026);
        assertThat(ledger.remainingHours()).isEqualTo(96);
        assertThat(ledger.defaultGrantApplied()).isTrue();
        assertThat(ledger.entries()).isEmpty();
    }

    @Test
    @DisplayName("getLedger - unknown user throws ResourceNotFoundException")
    void getLedger_userNotFound_throws() {
        when(userRepository.existsById(5L)).thenReturn(false);

        assertThatThrownBy(() -> service.getLedger(5L, 2026)).isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    @DisplayName("getLedger - year out of range throws InvalidRequestException")
    void getLedger_badYear_throws() {
        assertThatThrownBy(() -> service.getLedger(5L, 1999)).isInstanceOf(InvalidRequestException.class);
        assertThatThrownBy(() -> service.getLedger(5L, 2101)).isInstanceOf(InvalidRequestException.class);
    }

    @Test
    @DisplayName("getMyLedger - reads the user id from the JWT")
    void getMyLedger_usesTokenUserId() {
        TestDataFactory.actAsUser(5L);
        when(userRepository.existsById(5L)).thenReturn(true);
        when(entitlementRepository.findByUserIdAndLeaveYearOrderByIdAsc(5L, 2025)).thenReturn(List.of());
        when(leaveBalanceService.getBalance(5L, 2025))
                .thenReturn(new LeaveBalance(5L, 2025, 96, 0, 0, 96, true));

        assertThat(service.getMyLedger(2025).userId()).isEqualTo(5L);
    }

    @Test
    @DisplayName("getMyLedger - no user id in the token throws InvalidRequestException")
    void getMyLedger_noToken_throws() {
        assertThatThrownBy(() -> service.getMyLedger(2026)).isInstanceOf(InvalidRequestException.class);
    }
}
