package com.hrmanagement.feature.attendance;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.LocalDate;
import java.util.Optional;

public interface AttendanceRepository extends JpaRepository<Attendance, Long> {

    boolean existsByUserIdAndWorkDate(Long userId, LocalDate workDate);

    @EntityGraph(attributePaths = "user")
    Optional<Attendance> findByUserIdAndWorkDate(Long userId, LocalDate workDate);

    // Fetch the user together with the record to avoid N+1 and lazy-load errors in DTO mapping
    @Override
    @EntityGraph(attributePaths = "user")
    Optional<Attendance> findById(Long id);

    @Override
    @EntityGraph(attributePaths = "user")
    Page<Attendance> findAll(Pageable pageable);
}
