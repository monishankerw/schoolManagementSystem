package com.school.tenancy;

import com.school.dto.SchoolForm;
import com.school.entity.School;
import com.school.entity.User;
import com.school.entity.enums.RoleName;
import com.school.exception.BusinessException;
import com.school.repository.UserRepository;
import com.school.service.PasswordResetService;
import com.school.service.SchoolContext;
import com.school.service.SchoolService;
import com.school.service.UserService;
import com.school.utility.ReferenceGenerator;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import java.util.List;
import java.util.function.Supplier;

/**
 * What the administrator does for one school without opening it: its profile and its owners' accounts. Each call enters
 * the school first and starts its transaction there, so the same services and limits apply as for the school itself.
 */
@Service
@PreAuthorize("hasRole('SUPER_ADMIN')")
public class SchoolSupportService {

    private final SchoolDirectory schools;
    private final SchoolContext schoolContext;
    private final SchoolService schoolService;
    private final UserService userService;
    private final UserRepository users;
    private final PasswordResetService passwordResets;
    private final TransactionTemplate tx;

    public SchoolSupportService(SchoolDirectory schools, SchoolContext schoolContext, SchoolService schoolService,
                                UserService userService, UserRepository users, PasswordResetService passwordResets,
                                PlatformTransactionManager transactions) {
        this.schools = schools;
        this.schoolContext = schoolContext;
        this.schoolService = schoolService;
        this.userService = userService;
        this.users = users;
        this.passwordResets = passwordResets;
        this.tx = new TransactionTemplate(transactions);
    }

    private <T> T in(Long schoolId, Supplier<T> action) {
        if (schools.byId(schoolId).filter(s -> !s.platform()).isEmpty()) {
            throw new BusinessException("Institute not found.");
        }
        return SchoolScope.call(schoolId, () -> tx.execute(status -> action.get()));
    }

    public School school(Long schoolId) {
        return in(schoolId, schoolContext::currentSchool);
    }

    public void update(Long schoolId, SchoolForm form) {
        in(schoolId, () -> {
            form.setLogoUrl(schoolContext.currentSchool().getLogoUrl());   // the owner's choice, not on this form
            return schoolService.update(form);
        });
        schools.invalidate();
    }

    public List<User> owners(Long schoolId) {
        return in(schoolId, () -> users.findByRoleName(RoleName.OWNER.authority()));
    }

    /** @return the temporary password, shown once; with an email address the owner also gets a set-password link */
    public String addOwner(Long schoolId, String username, String fullName, String email) {
        String password = ReferenceGenerator.randomPassword(10);
        in(schoolId, () -> {
            if (email != null && users.existsByEmailIgnoreCase(email)) {
                throw new BusinessException("Email '" + email + "' is already used by another account of this school.");
            }
            return userService.createLinkedAccountNamed(username, fullName, email, RoleName.OWNER, password);
        });
        return password;
    }

    public String resetPassword(Long schoolId, Long userId) {
        return in(schoolId, () -> {
            requireOwner(userId);
            return userService.resetPassword(userId);
        });
    }

    public void toggle(Long schoolId, Long userId) {
        in(schoolId, () -> {
            requireOwner(userId);
            userService.toggleEnabled(userId);
            return null;
        });
    }

    /** After a school was added: its first owner gets the set-password link. */
    public void sendActivation(Long schoolId, Long userId) {
        in(schoolId, () -> passwordResets.sendActivation(requireOwner(userId)));
    }

    /** Other accounts of a school are the owner's business. */
    private User requireOwner(Long userId) {
        User user = userService.get(userId);
        if (!user.hasRole(RoleName.OWNER)) {
            throw new BusinessException("Only owner accounts are managed here.");
        }
        return user;
    }
}
