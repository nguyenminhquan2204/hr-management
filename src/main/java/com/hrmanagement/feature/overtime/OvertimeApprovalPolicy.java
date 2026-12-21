package com.hrmanagement.feature.overtime;

import java.util.Set;
import java.util.stream.Collectors;

import org.springframework.stereotype.Component;

import com.hrmanagement.exception.InvalidRequestException;
import com.hrmanagement.exception.LocalizedAccessDeniedException;
import com.hrmanagement.exception.LocalizedMessage;
import com.hrmanagement.feature.role.Role;
import com.hrmanagement.feature.user.User;

/**
 * Who may decide an overtime request: the same rule as leave (ADR-005, section 4, answer N7).
 * RBAC only checks the path, so this rule lives in the service layer:
 * <ul>
 *   <li>the request of an employee: HR, MANAGER or SUPER_ADMIN</li>
 *   <li>the request of an HR, MANAGER or SUPER_ADMIN: SUPER_ADMIN only</li>
 *   <li>nobody decides their own request</li>
 * </ul>
 */
@Component
public class OvertimeApprovalPolicy {

    static final String SUPER_ADMIN = "SUPER_ADMIN";
    private static final Set<String> STAFF_ROLES = Set.of("HR", "MANAGER", SUPER_ADMIN);

    /**
     * @throws InvalidRequestException when the decider is the owner of the request (400)
     * @throws LocalizedAccessDeniedException when the decider's role is not enough (403)
     */
    public void checkCanDecide(User decider, User requester) {
        if (decider.getId().equals(requester.getId())) {
            throw new InvalidRequestException(LocalizedMessage.of("error.overtime.decide.self"));
        }
        checkRoles(decider, requester);
    }

    /** Cancel by someone else follows the same role rule. The owner can always cancel (not checked here). */
    public void checkCanCancelForOthers(User canceller, User requester) {
        checkRoles(canceller, requester);
    }

    private void checkRoles(User decider, User requester) {
        Set<String> deciderRoles = roleNames(decider);
        boolean requesterIsStaff = roleNames(requester).stream().anyMatch(STAFF_ROLES::contains);
        boolean isAllowed = requesterIsStaff
                ? deciderRoles.contains(SUPER_ADMIN)
                : deciderRoles.stream().anyMatch(STAFF_ROLES::contains);
        if (!isAllowed) {
            throw new LocalizedAccessDeniedException(LocalizedMessage.of(requesterIsStaff
                    ? "error.overtime.decide.superAdminOnly"
                    : "error.overtime.decide.staffOnly"));
        }
    }

    private Set<String> roleNames(User user) {
        return user.getRoles().stream().map(Role::getName).collect(Collectors.toSet());
    }
}
