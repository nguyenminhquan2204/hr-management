package com.hrmanagement.feature.leave.request;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.hrmanagement.util.constant.LeaveRequestStatusEnum;

import java.time.Instant;
import java.time.LocalDate;
import java.util.Collection;
import java.util.List;

public interface LeaveRequestRepository
        extends JpaRepository<LeaveRequest, Long>, JpaSpecificationExecutor<LeaveRequest> {

    /** Requests of one user in the given statuses whose dates touch from..to (both ends included). */
    @Query("""
            SELECT r FROM LeaveRequest r
            WHERE r.user.id = :userId AND r.status IN :statuses
              AND r.fromDate <= :to AND r.toDate >= :from
            """)
    List<LeaveRequest> findByUserAndStatusesTouching(@Param("userId") Long userId,
            @Param("statuses") Collection<LeaveRequestStatusEnum> statuses,
            @Param("from") LocalDate from, @Param("to") LocalDate to);

    /** APPROVED requests of many users whose dates touch from..to, oldest first. One query for a batch. */
    @Query("""
            SELECT r FROM LeaveRequest r JOIN FETCH r.user
            WHERE r.user.id IN :userIds AND r.status = com.hrmanagement.util.constant.LeaveRequestStatusEnum.APPROVED
              AND r.fromDate <= :to AND r.toDate >= :from
            ORDER BY r.fromDate, r.id
            """)
    List<LeaveRequest> findApprovedTouching(@Param("userIds") Collection<Long> userIds,
            @Param("from") LocalDate from, @Param("to") LocalDate to);

    /** Number of APPROVED requests of a user created in [from, to). */
    @Query("""
            SELECT COUNT(r) FROM LeaveRequest r
            WHERE r.user.id = :userId AND r.status = com.hrmanagement.util.constant.LeaveRequestStatusEnum.APPROVED
              AND r.createdAt >= :from AND r.createdAt < :to
            """)
    long countApprovedCreatedBetween(@Param("userId") Long userId,
            @Param("from") Instant from, @Param("to") Instant to);
}
