package com.hrmanagement.feature.leave.request;

import com.hrmanagement.feature.leave.calc.LeaveSpan;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.PredicateSpecification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.hrmanagement.dto.ResultPaginationDTO;
import com.hrmanagement.exception.ConflictException;
import com.hrmanagement.exception.LocalizedMessage;
import com.hrmanagement.exception.InvalidRequestException;
import com.hrmanagement.exception.ResourceNotFoundException;
import com.hrmanagement.feature.leave.request.dto.CreateLeaveRequestRequest;
import com.hrmanagement.feature.leave.request.dto.LeaveRequestFilterRequest;
import com.hrmanagement.feature.leave.request.dto.LeaveRequestResponse;
import com.hrmanagement.feature.statistic.summary.RecomputeService;
import com.hrmanagement.feature.user.User;
import com.hrmanagement.feature.user.UserRepository;
import com.hrmanagement.security.SecurityUtil;
import com.hrmanagement.util.constant.LeaveRequestStatusEnum;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;

@Service
public class LeaveRequestServiceImpl implements LeaveRequestService {

    private final LeaveRequestRepository leaveRequestRepository;
    private final UserRepository userRepository;
    private final LeaveRequestValidator validator;
    private final LeaveApprovalPolicy approvalPolicy;
    private final RecomputeService recomputeService;
    private final Clock clock;

    public LeaveRequestServiceImpl(LeaveRequestRepository leaveRequestRepository, UserRepository userRepository,
            LeaveRequestValidator validator, LeaveApprovalPolicy approvalPolicy,
            RecomputeService recomputeService, Clock clock) {
        this.leaveRequestRepository = leaveRequestRepository;
        this.userRepository = userRepository;
        this.validator = validator;
        this.approvalPolicy = approvalPolicy;
        this.recomputeService = recomputeService;
        this.clock = clock;
    }

    @Override
    @Transactional
    public LeaveRequestResponse create(CreateLeaveRequestRequest request) {
        User user = currentUser();
        LeaveSpan span = validator.validate(user.getId(), request);

        LeaveRequest entity = new LeaveRequest();
        entity.setUser(user);
        entity.applySpan(span);
        entity.setReason(request.reason() == null || request.reason().isBlank() ? null : request.reason().trim());
        // A PENDING request changes no number, so nothing is recomputed yet
        return LeaveRequestResponse.fromEntity(leaveRequestRepository.save(entity));
    }

    @Override
    @Transactional(readOnly = true)
    public ResultPaginationDTO getMine(LeaveRequestFilterRequest filter, Pageable pageable) {
        Long userId = currentUser().getId();
        return list(LeaveRequestSpecification.build(filter, userId), pageable);
    }

    @Override
    @Transactional(readOnly = true)
    public ResultPaginationDTO getAll(LeaveRequestFilterRequest filter, Pageable pageable) {
        return list(LeaveRequestSpecification.build(filter, null), pageable);
    }

    @Override
    @Transactional
    public LeaveRequestResponse approve(Long id) {
        return decide(id, LeaveRequestStatusEnum.APPROVED);
    }

    @Override
    @Transactional
    public LeaveRequestResponse reject(Long id) {
        return decide(id, LeaveRequestStatusEnum.REJECTED);
    }

    @Override
    @Transactional
    public LeaveRequestResponse cancel(Long id) {
        LeaveRequest entity = findOrThrow(id);
        User caller = currentUser();
        LeaveRequestStatusEnum before = entity.getStatus();
        if (before != LeaveRequestStatusEnum.PENDING && before != LeaveRequestStatusEnum.APPROVED) {
            throw new ConflictException(LocalizedMessage.of("error.leave.cancel.notAllowed", String.valueOf(before)));
        }
        if (!entity.getUser().getId().equals(caller.getId())) {
            approvalPolicy.checkCanCancelForOthers(caller, entity.getUser());
        }
        entity.setStatus(LeaveRequestStatusEnum.CANCELLED);
        LeaveRequest saved = leaveRequestRepository.save(entity);
        if (before == LeaveRequestStatusEnum.APPROVED) {
            recomputeAfterChange(saved);
        }
        return LeaveRequestResponse.fromEntity(saved);
    }

    // Approve and reject differ only in the new status
    private LeaveRequestResponse decide(Long id, LeaveRequestStatusEnum newStatus) {
        LeaveRequest entity = findOrThrow(id);
        if (entity.getStatus() != LeaveRequestStatusEnum.PENDING) {
            throw new ConflictException(LocalizedMessage.of("error.leave.decide.notPending", String.valueOf(entity.getStatus())));
        }
        User decider = currentUser();
        approvalPolicy.checkCanDecide(decider, entity.getUser());

        entity.setStatus(newStatus);
        entity.setDecidedBy(decider.getId());
        entity.setDecidedAt(Instant.now(clock));
        LeaveRequest saved = leaveRequestRepository.save(entity);
        if (newStatus == LeaveRequestStatusEnum.APPROVED) {
            recomputeAfterChange(saved);
        }
        return LeaveRequestResponse.fromEntity(saved);
    }

    // An approved request moves paid leave, and the balance is spent in date order. So every later day
    // of the same year can change too. The balance does not carry over, so the year end of the last day is enough.
    // Days that are not past yet are cut inside recomputePast: the end-of-day job handles them.
    private void recomputeAfterChange(LeaveRequest request) {
        LocalDate yearEnd = LocalDate.of(request.getToDate().getYear(), 12, 31);
        recomputeService.recomputePast(request.getUser().getId(), request.getFromDate(), yearEnd);
    }

    private ResultPaginationDTO list(PredicateSpecification<LeaveRequest> spec,
            Pageable pageable) {
        Page<LeaveRequestResponse> page = leaveRequestRepository.findBy(spec, q -> q.page(pageable))
                .map(LeaveRequestResponse::fromEntity);
        return ResultPaginationDTO.fromPage(page);
    }

    private LeaveRequest findOrThrow(Long id) {
        return leaveRequestRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Leave request", "id", id));
    }

    // The id comes from the JWT only, never from the client
    private User currentUser() {
        Long userId = SecurityUtil.getCurrentUserId()
                .orElseThrow(() -> new InvalidRequestException(LocalizedMessage.of("error.auth.userId.missing")));
        return userRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("User", "id", userId));
    }
}
