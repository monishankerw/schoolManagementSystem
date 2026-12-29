package com.school.security;

import com.school.tenancy.CurrentSchool;
import com.school.entity.User;
import com.school.exception.BusinessException;
import com.school.exception.ResourceNotFoundException;
import com.school.repository.UserRepository;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;

import java.util.Optional;

/** Access to the authenticated user from service code. */
@Service
public class CurrentUserService {

    private final UserRepository userRepository;
    private final CurrentSchool currentSchool;

    public CurrentUserService(UserRepository userRepository, CurrentSchool currentSchool) {
        this.currentSchool = currentSchool;
        this.userRepository = userRepository;
    }

    public Optional<SecurityUser> principal() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth != null && auth.getPrincipal() instanceof SecurityUser user) {
            return Optional.of(user);
        }
        return Optional.empty();
    }

    public String username() {
        return principal().map(this::nameForRecords).orElse("system");
    }

    /** The administrator at work in a school: opened it, or manages its owners from the list of schools. */
    private boolean isGuest(SecurityUser p) {
        Long school = currentSchool.idOrNull();
        return p.isVisiting() || school != null && !school.equals(p.getSchoolId());
    }

    /** A school may have its own user called "superadmin", so the administrator is marked. Columns hold 60 characters. */
    private String nameForRecords(SecurityUser p) {
        if (!isGuest(p)) {
            return p.getUsername();
        }
        String name = p.getUsername();
        return name.substring(0, Math.min(name.length(), 43)) + " (administrator)";
    }

    /**
     * Managed reference to the current user (no SELECT is issued until a property is read). Null while the administrator works in
     * a school: that account is not visible there, so a record pointing to it could not be opened afterwards. The audit log
     * says who it was.
     */
    public User currentUserReference() {
        return principal().filter(p -> !isGuest(p)).map(p -> userRepository.getReferenceById(p.getId())).orElse(null);
    }

    public User requireCurrentUser() {
        if (principal().map(SecurityUser::isVisiting).orElse(false)) {
            throw new BusinessException("Go back to all institutes to see or change your own account.");
        }
        Long id = principal().map(SecurityUser::getId)
                .orElseThrow(() -> new ResourceNotFoundException("No authenticated user"));
        return userRepository.findById(id).orElseThrow(() -> new ResourceNotFoundException("User", id));
    }
}
