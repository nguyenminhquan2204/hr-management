package com.hrmanagement.feature.leave.request;

import com.hrmanagement.feature.leave.calc.LeaveSpan;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

import org.hibernate.annotations.SQLDelete;
import org.hibernate.annotations.SQLRestriction;

import com.hrmanagement.entity.BaseEntity;
import com.hrmanagement.feature.user.User;
import com.hrmanagement.util.constant.HalfDaySessionEnum;
import com.hrmanagement.util.constant.LeaveDurationTypeEnum;
import com.hrmanagement.util.constant.LeaveRequestStatusEnum;
import com.hrmanagement.util.constant.LeaveTypeEnum;

import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;

/**
 * A request to take leave (ADR-005, 5.2). The dates and times never change after creation:
 * only the status does (PENDING to APPROVED, REJECTED or CANCELLED).
 */
@Entity
@Table(name = "leave_requests", indexes = {
        @Index(name = "idx_leave_requests_user_dates", columnList = "user_id, from_date, to_date"),
        @Index(name = "idx_leave_requests_user_created", columnList = "user_id, created_at")
})
@SQLDelete(sql = "UPDATE leave_requests SET deleted_at = NOW(6) WHERE id = ?")
@SQLRestriction("deleted_at IS NULL")
public class LeaveRequest extends BaseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private LeaveTypeEnum type;

    @Enumerated(EnumType.STRING)
    @Column(name = "duration_type", nullable = false, length = 20)
    private LeaveDurationTypeEnum durationType;

    @Column(name = "from_date", nullable = false)
    private LocalDate fromDate;

    @Column(name = "to_date", nullable = false)
    private LocalDate toDate;

    @Enumerated(EnumType.STRING)
    @Column(name = "half_day_session", length = 20)
    private HalfDaySessionEnum halfDaySession;

    @Column(name = "from_time")
    private LocalTime fromTime;

    @Column(name = "to_time")
    private LocalTime toTime;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private LeaveRequestStatusEnum status = LeaveRequestStatusEnum.PENDING;

    @Column(length = 500)
    private String reason;

    @Column(name = "decided_by")
    private Long decidedBy;

    @Column(name = "decided_at")
    private Instant decidedAt;

    public LeaveRequest() {
    }

    /** The part of the request that decides which hours it covers. */
    public LeaveSpan toSpan() {
        return new LeaveSpan(type, durationType, fromDate, toDate, halfDaySession, fromTime, toTime);
    }

    /** Copies the dates and times of a checked span into this request. */
    public void applySpan(LeaveSpan span) {
        this.type = span.type();
        this.durationType = span.durationType();
        this.fromDate = span.fromDate();
        this.toDate = span.toDate();
        this.halfDaySession = span.halfDaySession();
        this.fromTime = span.fromTime();
        this.toTime = span.toTime();
    }

    public Long getId() {
        return id;
    }

    public User getUser() {
        return user;
    }

    public void setUser(User user) {
        this.user = user;
    }

    public LeaveTypeEnum getType() {
        return type;
    }

    public LeaveDurationTypeEnum getDurationType() {
        return durationType;
    }

    public LocalDate getFromDate() {
        return fromDate;
    }

    public LocalDate getToDate() {
        return toDate;
    }

    public HalfDaySessionEnum getHalfDaySession() {
        return halfDaySession;
    }

    public LocalTime getFromTime() {
        return fromTime;
    }

    public LocalTime getToTime() {
        return toTime;
    }

    public LeaveRequestStatusEnum getStatus() {
        return status;
    }

    public void setStatus(LeaveRequestStatusEnum status) {
        this.status = status;
    }

    public String getReason() {
        return reason;
    }

    public void setReason(String reason) {
        this.reason = reason;
    }

    public Long getDecidedBy() {
        return decidedBy;
    }

    public void setDecidedBy(Long decidedBy) {
        this.decidedBy = decidedBy;
    }

    public Instant getDecidedAt() {
        return decidedAt;
    }

    public void setDecidedAt(Instant decidedAt) {
        this.decidedAt = decidedAt;
    }
}
