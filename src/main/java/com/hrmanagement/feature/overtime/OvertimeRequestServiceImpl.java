package com.hrmanagement.feature.overtime;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.PredicateSpecification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.hrmanagement.dto.ResultPaginationDTO;
import com.hrmanagement.exception.ConflictException;
import com.hrmanagement.exception.InvalidRequestException;
import com.hrmanagement.exception.LocalizedMessage;
import com.hrmanagement.exception.ResourceNotFoundException;
import com.hrmanagement.feature.overtime.dto.CreateOvertimeRequestRequest;
import com.hrmanagement.feature.overtime.dto.OvertimeRequestFilterRequest;
import com.hrmanagement.feature.overtime.dto.OvertimeRequestResponse;
import com.hrmanagement.feature.statistic.summary.RecomputeService;
import com.hrmanagement.feature.user.User;
import com.hrmanagement.feature.user.UserRepository;
import com.hrmanagement.security.SecurityUtil;
import com.hrmanagement.util.constant.OvertimeRequestStatusEnum;

import java.time.Clock;
import java.time.Instant;

@Service
public class OvertimeRequestServiceImpl implements OvertimeRequestService {

    private final OvertimeRequestRepository overtimeRequestRepository;
    private final UserRepository userRepository;
    private final OvertimeRequestValidator validator;
    private final OvertimeApprovalPolicy approvalPolicy;
    private final RecomputeService recomputeService;
    private final Clock clock;

    public OvertimeRequestServiceImpl(OvertimeRequestRepository overtimeRequestRepository,
            UserRepository userRepository, OvertimeRequestValidator validator,
            OvertimeApprovalPolicy approvalPolicy, RecomputeService recomputeService, Clock clock) {
        this.overtimeRequestRepository = overtimeRequestRepository;
        this.userRepository = userRepository;
        this.validator = validator;
        this.approvalPolicy = approvalPolicy;
        this.recomputeService = recomputeService;
        this.clock = clock;
    }

    @Override
    @Transactional
    public OvertimeRequestResponse create(CreateOvertimeRequestRequest request) {
        User user = currentUser();
        validator.validate(user.getId(), request);

        OvertimeRequest entity = new OvertimeRequest();
        entity.setUser(user);
        entity.setWorkDate(request.workDate());
        entity.setStartTime(request.startTime());
        entity.setEndTime(request.endTime());
        entity.setReason(request.reason() == null || request.reason().isBlank() ? null : request.reason().trim());
        // A PENDING request changes no number, so nothing is recomputed yet
        return OvertimeRequestResponse.fromEntity(overtimeRequestRepository.save(entity));
    }

    @Override
    @Transactional(readOnly = true)
    public ResultPaginationDTO getMine(OvertimeRequestFilterRequest filter, Pageable pageable) {
        return list(OvertimeRequestSpecification.build(filter, currentUser().getId()), pageable);
    }

    @Override
    @Transactional(readOnly = true)
    public ResultPaginationDTO getAll(OvertimeRequestFilterRequest filter, Pageable pageable) {
        return list(OvertimeRequestSpecification.build(filter, null), pageable);
    }

    @Override
    @Transactional
    public OvertimeRequestResponse approve(Long id) {
        return decide(id, OvertimeRequestStatusEnum.APPROVED);
    }

    @Override
    @Transactional
    public OvertimeRequestResponse reject(Long id) {
        return decide(id, OvertimeRequestStatusEnum.REJECTED);
    }

    @Override
    @Transactional
    public OvertimeRequestResponse cancel(Long id) {
        OvertimeRequest entity = findOrThrow(id);
        User caller = currentUser();
        OvertimeRequestStatusEnum before = entity.getStatus();
        if (before != OvertimeRequestStatusEnum.PENDING && before != OvertimeRequestStatusEnum.APPROVED) {
            throw new ConflictException(
                    LocalizedMessage.of("error.overtime.cancel.notAllowed", String.valueOf(before)));
        }
        if (!entity.getUser().getId().equals(caller.getId())) {
            approvalPolicy.checkCanCancelForOthers(caller, entity.getUser());
        }
        entity.setStatus(OvertimeRequestStatusEnum.CANCELLED);
        OvertimeRequest saved = overtimeRequestRepository.save(entity);
        if (before == OvertimeRequestStatusEnum.APPROVED) {
            recomputeAfterChange(saved);
        }
        return OvertimeRequestResponse.fromEntity(saved);
    }

    // Approve and reject differ only in the new status
    private OvertimeRequestResponse decide(Long id, OvertimeRequestStatusEnum newStatus) {
        OvertimeRequest entity = findOrThrow(id);
        if (entity.getStatus() != OvertimeRequestStatusEnum.PENDING) {
            throw new ConflictException(
                    LocalizedMessage.of("error.overtime.decide.notPending", String.valueOf(entity.getStatus())));
        }
        User decider = currentUser();
        approvalPolicy.checkCanDecide(decider, entity.getUser());

        entity.setStatus(newStatus);
        entity.setDecidedBy(decider.getId());
        entity.setDecidedAt(Instant.now(clock));
        OvertimeRequest saved = overtimeRequestRepository.save(entity);
        if (newStatus == OvertimeRequestStatusEnum.APPROVED) {
            recomputeAfterChange(saved);
        }
        return OvertimeRequestResponse.fromEntity(saved);
    }

    // Overtime does not touch the leave balance, so only the day of the request changes.
    // A day that is not past yet is skipped inside recomputeIfPast: the end-of-day job handles it.
    private void recomputeAfterChange(OvertimeRequest request) {
        recomputeService.recomputeIfPast(request.getUser().getId(), request.getWorkDate());
    }

    private ResultPaginationDTO list(PredicateSpecification<OvertimeRequest> spec, Pageable pageable) {
        Page<OvertimeRequestResponse> page = overtimeRequestRepository.findBy(spec, q -> q.page(pageable))
                .map(OvertimeRequestResponse::fromEntity);
        return ResultPaginationDTO.fromPage(page);
    }

    private OvertimeRequest findOrThrow(Long id) {
        return overtimeRequestRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Overtime request", "id", id));
    }

    // The id comes from the JWT only, never from the client
    private User currentUser() {
        Long userId = SecurityUtil.getCurrentUserId()
                .orElseThrow(() -> new InvalidRequestException(LocalizedMessage.of("error.auth.userId.missing")));
        return userRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("User", "id", userId));
    }
}
