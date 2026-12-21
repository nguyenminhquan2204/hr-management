package com.hrmanagement.feature.overtime;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.hrmanagement.util.constant.OvertimeRequestStatusEnum;

import java.time.LocalDate;
import java.util.Collection;
import java.util.List;

public interface OvertimeRequestRepository
        extends JpaRepository<OvertimeRequest, Long>, JpaSpecificationExecutor<OvertimeRequest> {

    /** Requests of one user on one day in the given statuses. Used to find an overlap. */
    List<OvertimeRequest> findByUserIdAndWorkDateAndStatusIn(Long userId, LocalDate workDate,
            Collection<OvertimeRequestStatusEnum> statuses);

    /** APPROVED requests of many users from..to (both ends included). One query for a batch. */
    @Query("""
            SELECT r FROM OvertimeRequest r JOIN FETCH r.user
            WHERE r.user.id IN :userIds
              AND r.status = com.hrmanagement.util.constant.OvertimeRequestStatusEnum.APPROVED
              AND r.workDate BETWEEN :from AND :to
            """)
    List<OvertimeRequest> findApprovedBetween(@Param("userIds") Collection<Long> userIds,
            @Param("from") LocalDate from, @Param("to") LocalDate to);
}
