package com.hrmanagement.feature.attendance;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface AttendanceRepository extends JpaRepository<Attendance, Long> {

    /** Read by the statistic module (daily summary job). */
    List<Attendance> findByUserIdInAndWorkDateBetween(Collection<Long> userIds, LocalDate from, LocalDate to);

    boolean existsByUserIdAndWorkDate(Long userId, LocalDate workDate);

    @EntityGraph(attributePaths = "user")
    Optional<Attendance> findByUserIdAndWorkDate(Long userId, LocalDate workDate);

    // Fetch the user together with the record to avoid N+1 and lazy-load errors in DTO mapping
    @Override
    @EntityGraph(attributePaths = "user")
    Optional<Attendance> findById(Long id);

    // Used when a user is soft-deleted: hide all of that user's records too
    @Modifying
    @Query("UPDATE Attendance a SET a.deletedAt = :deletedAt, a.deletedBy = :deletedBy WHERE a.user.id = :userId")
    int softDeleteAllByUserId(@Param("userId") Long userId,
            @Param("deletedAt") Instant deletedAt,
            @Param("deletedBy") Long deletedBy);

    @Override
    @EntityGraph(attributePaths = "user")
    Page<Attendance> findAll(Pageable pageable);
}
