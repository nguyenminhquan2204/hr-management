package com.hrmanagement.feature.leave.entitlement;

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
import com.hrmanagement.util.constant.LeaveEntitlementKindEnum;

/**
 * One line of the annual leave ledger (ADR-005, 5.3). Lines are only added, never edited:
 * there is no update or delete API. {@code created_by} tells who made the change.
 */
@Entity
@Table(name = "leave_entitlements",
        indexes = @Index(name = "idx_leave_entitlements_user_year", columnList = "user_id, leave_year"))
@SQLDelete(sql = "UPDATE leave_entitlements SET deleted_at = NOW(6) WHERE id = ?")
@SQLRestriction("deleted_at IS NULL")
public class LeaveEntitlement extends BaseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    /** Column is not named "year" to stay clear of the SQL function name. */
    @Column(name = "leave_year", nullable = false)
    private int leaveYear;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private LeaveEntitlementKindEnum kind;

    /** Working hours. Negative only for ADJUST. */
    @Column(nullable = false)
    private double hours;

    @Column(length = 255)
    private String note;

    public LeaveEntitlement() {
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

    public int getLeaveYear() {
        return leaveYear;
    }

    public void setLeaveYear(int leaveYear) {
        this.leaveYear = leaveYear;
    }

    public LeaveEntitlementKindEnum getKind() {
        return kind;
    }

    public void setKind(LeaveEntitlementKindEnum kind) {
        this.kind = kind;
    }

    public double getHours() {
        return hours;
    }

    public void setHours(double hours) {
        this.hours = hours;
    }

    public String getNote() {
        return note;
    }

    public void setNote(String note) {
        this.note = note;
    }
}
