package com.hrmanagement.feature.leave.request;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.security.access.AccessDeniedException;

import com.hrmanagement.exception.InvalidRequestException;
import com.hrmanagement.feature.role.Role;
import com.hrmanagement.feature.user.User;

import java.util.Arrays;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** Answer N7 of ADR-005: who decides whose request. */
class LeaveApprovalPolicyTest {

    private final LeaveApprovalPolicy policy = new LeaveApprovalPolicy();

    private User userWith(long id, String... roleNames) {
        User user = new User();
        user.setId(id);
        user.setRoles(Arrays.stream(roleNames).map(name -> {
            Role role = new Role();
            role.setName(name);
            return role;
        }).toList());
        return user;
    }

    @Test
    @DisplayName("HR, MANAGER and SUPER_ADMIN can decide an employee's request")
    void employee_decidedByStaff_ok() {
        User employee = userWith(1, "USER");

        assertThatCode(() -> policy.checkCanDecide(userWith(2, "HR"), employee)).doesNotThrowAnyException();
        assertThatCode(() -> policy.checkCanDecide(userWith(3, "MANAGER"), employee)).doesNotThrowAnyException();
        assertThatCode(() -> policy.checkCanDecide(userWith(4, "SUPER_ADMIN"), employee)).doesNotThrowAnyException();
    }

    @Test
    @DisplayName("an employee cannot decide a request (403)")
    void employee_decidedByEmployee_denied() {
        assertThatThrownBy(() -> policy.checkCanDecide(userWith(2, "USER"), userWith(1, "USER")))
                .isInstanceOf(AccessDeniedException.class);
    }

    @Test
    @DisplayName("the request of an HR or MANAGER is decided by SUPER_ADMIN only")
    void staff_decidedBySuperAdminOnly() {
        User hr = userWith(1, "HR");

        assertThatThrownBy(() -> policy.checkCanDecide(userWith(2, "HR"), hr))
                .isInstanceOf(AccessDeniedException.class);
        assertThatThrownBy(() -> policy.checkCanDecide(userWith(3, "MANAGER"), hr))
                .isInstanceOf(AccessDeniedException.class);
        assertThatCode(() -> policy.checkCanDecide(userWith(4, "SUPER_ADMIN"), hr)).doesNotThrowAnyException();
        assertThatThrownBy(() -> policy.checkCanDecide(userWith(3, "HR"), userWith(5, "MANAGER")))
                .isInstanceOf(AccessDeniedException.class);
    }

    @Test
    @DisplayName("the request of a SUPER_ADMIN is decided by another SUPER_ADMIN")
    void superAdmin_decidedByOtherSuperAdmin() {
        User admin = userWith(1, "SUPER_ADMIN");

        assertThatCode(() -> policy.checkCanDecide(userWith(2, "SUPER_ADMIN"), admin)).doesNotThrowAnyException();
        assertThatThrownBy(() -> policy.checkCanDecide(userWith(3, "HR"), admin))
                .isInstanceOf(AccessDeniedException.class);
    }

    @Test
    @DisplayName("nobody decides their own request (400), even a SUPER_ADMIN")
    void selfDecision_isBadRequest() {
        User admin = userWith(1, "SUPER_ADMIN");

        assertThatThrownBy(() -> policy.checkCanDecide(admin, admin)).isInstanceOf(InvalidRequestException.class);
    }

    @Test
    @DisplayName("a user with a staff role AND a plain role counts as staff")
    void mixedRoles_countAsStaff() {
        User requester = userWith(1, "USER", "HR");

        assertThatThrownBy(() -> policy.checkCanDecide(userWith(2, "MANAGER"), requester))
                .isInstanceOf(AccessDeniedException.class);
    }

    @Test
    @DisplayName("cancel by someone else follows the same role rule, with no self check")
    void cancelForOthers_followsRoleRule() {
        assertThatCode(() -> policy.checkCanCancelForOthers(userWith(2, "HR"), userWith(1, "USER")))
                .doesNotThrowAnyException();
        assertThatThrownBy(() -> policy.checkCanCancelForOthers(userWith(2, "USER"), userWith(1, "USER")))
                .isInstanceOf(AccessDeniedException.class);
    }
}
