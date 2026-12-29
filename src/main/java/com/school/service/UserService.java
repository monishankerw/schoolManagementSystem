package com.school.service;

import java.util.stream.Collectors;
import java.util.Set;
import com.school.repository.EmployeeRepository;
import com.school.repository.ParentRepository;
import com.school.repository.StudentRepository;
import com.school.dto.PasswordChangeForm;
import com.school.dto.UserForm;
import com.school.entity.Role;
import com.school.entity.User;
import com.school.entity.enums.RoleName;
import com.school.exception.BusinessException;
import com.school.exception.DuplicateResourceException;
import com.school.exception.ResourceNotFoundException;
import com.school.repository.RoleRepository;
import com.school.repository.UserRepository;
import com.school.security.CurrentUserService;
import com.school.security.PasswordPolicy;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.util.HashSet;
import java.util.List;
import java.util.Objects;

@Service
public class UserService {

    private final UserRepository userRepository;
    private final RoleRepository roleRepository;
    private final PasswordEncoder passwordEncoder;
    private final CurrentUserService currentUserService;
    private final AuditService auditService;
    private final StudentRepository studentRepository;
    private final ParentRepository parentRepository;
    private final EmployeeRepository employeeRepository;
    private final PasswordResetService passwordResets;
    private final com.school.security.UserSessions sessions;
    private final MediaService media;

    public UserService(UserRepository userRepository, RoleRepository roleRepository, PasswordEncoder passwordEncoder,
                       CurrentUserService currentUserService, AuditService auditService,
                       StudentRepository studentRepository, ParentRepository parentRepository,
                       EmployeeRepository employeeRepository, PasswordResetService passwordResets,
                       com.school.security.UserSessions sessions, MediaService media) {
        this.media = media;
        this.sessions = sessions;
        this.passwordResets = passwordResets;
        this.studentRepository = studentRepository;
        this.parentRepository = parentRepository;
        this.employeeRepository = employeeRepository;
        this.userRepository = userRepository;
        this.roleRepository = roleRepository;
        this.passwordEncoder = passwordEncoder;
        this.currentUserService = currentUserService;
        this.auditService = auditService;
    }

    @Transactional(readOnly = true)
    public Page<User> search(String q, Pageable pageable) {
        return userRepository.search(q, pageable);
    }

    @Transactional(readOnly = true)
    public User get(Long id) {
        return userRepository.findById(id).orElseThrow(() -> new ResourceNotFoundException("User", id));
    }

    /** Roles the form may offer: student, parent and teacher only when the account is linked to such a person. */
    @Transactional(readOnly = true)
    public List<Role> assignableRoles(Long userId) {
        Set<String> current = userId == null ? Set.of() : roleNames(get(userId));
        return roleRepository.findAllByOrderByNameAsc().stream()
                .filter(r -> current.contains(r.getName()) || isLinked(userId, r.getName())).toList();
    }

    private static Set<String> roleNames(User user) {
        return user.getRoles().stream().map(Role::getName).collect(Collectors.toSet());
    }

    /** A student, parent or teacher login without its person record would show empty pages. */
    private boolean isLinked(Long userId, String role) {
        if (role.equals(RoleName.SUPER_ADMIN.authority())) {
            return false;   // never given out by a school
        }
        if (role.equals(RoleName.STUDENT.authority())) {
            return userId != null && studentRepository.findByUserId(userId).isPresent();
        }
        if (role.equals(RoleName.PARENT.authority())) {
            return userId != null && parentRepository.findByUserId(userId).isPresent();
        }
        if (role.equals(RoleName.TEACHER.authority())) {
            return userId != null && employeeRepository.findByUserId(userId).isPresent();
        }
        return true;
    }

    @Transactional
    public User save(UserForm form) {
        boolean creating = form.getId() == null;
        String username = form.getUsername().trim();
        String email = StringUtils.hasText(form.getEmail()) ? form.getEmail().trim() : null;

        User user = creating ? new User() : get(form.getId());
        if (creating && userRepository.existsByUsernameIgnoreCase(username)) {
            throw new DuplicateResourceException("Username '" + username + "' is already taken.");
        }
        if (email != null && (creating ? userRepository.existsByEmailIgnoreCase(email)
                : userRepository.existsByEmailIgnoreCaseAndIdNot(email, form.getId()))) {
            throw new DuplicateResourceException("Email '" + email + "' is already used by another account.");
        }
        List<Role> roles = roleRepository.findByNameIn(form.getRoles());
        if (roles.isEmpty() || roles.size() != form.getRoles().size()) {
            throw new BusinessException("Select valid roles.");
        }
        if (form.getRoles().contains(RoleName.SUPER_ADMIN.authority())) {
            throw new BusinessException("Select valid roles.");
        }
        Set<String> current = roleNames(user);
        for (Role r : roles) {
            if (!current.contains(r.getName()) && !isLinked(form.getId(), r.getName())) {
                throw new BusinessException("Student, parent and teacher logins must belong to a person on record. "
                        + "Use Users & roles > Create login and pick the person.");
            }
        }
        boolean editingSelf = !creating && currentUserService.principal()
                .map(p -> Objects.equals(p.getId(), form.getId())).orElse(false);
        if (editingSelf && (!form.isEnabled()
                || roles.stream().noneMatch(r -> r.getName().equals(RoleName.OWNER.authority())))) {
            throw new BusinessException("You cannot disable your own account or remove your own owner role.");
        }

        if (creating) {
            user.setUsername(username);
            setTemporaryPassword(user, form.getPassword());
        } else if (StringUtils.hasText(form.getPassword())) {
            setTemporaryPassword(user, form.getPassword());
            user.setMustChangePassword(!editingSelf);
        }
        user.setFullName(form.getFullName().trim());
        if (!java.util.Objects.equals(email == null ? null : email.toLowerCase(),
                user.getEmail() == null ? null : user.getEmail().toLowerCase())) {
            user.setEmailVerified(false);   // a new address must be verified again
        }
        user.setEmail(email);
        user.setPhone(StringUtils.hasText(form.getPhone()) ? form.getPhone().trim() : null);
        user.setEnabled(form.isEnabled());
        user.setRoles(new HashSet<>(roles));
        User saved = userRepository.save(user);
        if (!creating && !editingSelf && (!saved.isEnabled() || StringUtils.hasText(form.getPassword())
                || !current.equals(form.getRoles()))) {
            sessions.end(saved.getId());
        }
        auditService.log(creating ? "CREATE" : "UPDATE", "User", saved.getId(),
                "User " + saved.getUsername() + " roles=" + form.getRoles());
        if (creating && saved.isEnabled()) {
            passwordResets.sendActivation(saved);
        }
        return saved;
    }

    /** Creates a login for a person record (student, parent, employee) with a generated temporary password. */
    @Transactional
    public User createLinkedAccount(String preferredUsername, String fullName, String email, RoleName role,
                                    String temporaryPassword) {
        return createAccount(uniqueUsername(preferredUsername), fullName, email, role, temporaryPassword);
    }

    /** Same, with the username the owner chose. */
    @Transactional
    public User createLinkedAccountNamed(String username, String fullName, String email, RoleName role, String password) {
        String name = username.trim();
        if (userRepository.existsByUsernameIgnoreCase(name)) {
            throw new DuplicateResourceException("Username '" + name + "' is already taken.");
        }
        PasswordPolicy.require(password);
        return createAccount(name, fullName, email, role, password);
    }

    private User createAccount(String username, String fullName, String email, RoleName role, String temporaryPassword) {
        Role r = roleRepository.findByName(role.authority())
                .orElseThrow(() -> new IllegalStateException("Missing role " + role));
        User user = new User();
        user.setUsername(username);
        user.setFullName(fullName);
        user.setEmail(StringUtils.hasText(email) && !userRepository.existsByEmailIgnoreCase(email) ? email : null);
        setTemporaryPassword(user, temporaryPassword);
        user.setEnabled(true);
        user.setRoles(new HashSet<>(List.of(r)));
        User saved = userRepository.save(user);
        auditService.log("CREATE", "User", saved.getId(), "Portal account " + username + " (" + role + ")");
        passwordResets.sendActivation(saved, email);
        return saved;
    }

    @Transactional
    public com.school.security.SecurityUser changeOwnPassword(PasswordChangeForm form) {
        if (!form.getNewPassword().equals(form.getConfirmPassword())) {
            throw new BusinessException("New password and confirmation do not match.");
        }
        User user = currentUserService.requireCurrentUser();
        if (!passwordEncoder.matches(form.getCurrentPassword(), user.getPassword())) {
            throw new BusinessException("Current password is incorrect.");
        }
        if (passwordEncoder.matches(form.getNewPassword(), user.getPassword())) {
            throw new BusinessException("Choose a password you are not using already.");
        }
        user.setPassword(passwordEncoder.encode(form.getNewPassword()));
        user.setMustChangePassword(false);
        auditService.log("PASSWORD_CHANGE", "User", user.getId(), "Password changed by user");
        return new com.school.security.SecurityUser(user);
    }

    private void setTemporaryPassword(User user, String password) {
        PasswordPolicy.require(password);
        user.setPassword(passwordEncoder.encode(password));
        user.setMustChangePassword(true);   // somebody else knows it
    }

    /** Gives the account a new temporary password, shown once, and unlocks it. */
    @Transactional
    public String resetPassword(Long id) {
        requireOther(id, "Change your own password on your profile page.");
        User user = get(id);
        String password = com.school.utility.ReferenceGenerator.randomPassword(10);
        setTemporaryPassword(user, password);
        userRepository.flush();
        userRepository.unlock(id);
        sessions.end(id);
        auditService.log("PASSWORD_RESET", "User", id, "Temporary password set for " + user.getUsername());
        return password;
    }

    /** A student without an own address: the link goes to the parent. */
    @Transactional
    public void mailStudentLogin(com.school.entity.Student student) {
        if (!StringUtils.hasText(student.getEmail())) {
            passwordResets.sendActivation(student.getUser(), contactEmail(student));
        }
    }

    /** Where to write to the person of this login, or null. */
    @Transactional(readOnly = true)
    public String contactEmail(String username) {
        return userRepository.findByUsernameIgnoreCase(username).map(this::contactEmail).orElse(null);
    }

    private String contactEmail(User user) {
        if (StringUtils.hasText(user.getEmail())) {
            return user.getEmail();
        }
        return studentRepository.findByUserId(user.getId()).map(UserService::contactEmail)
                .or(() -> parentRepository.findByUserId(user.getId()).map(com.school.entity.Parent::getEmail))
                .or(() -> employeeRepository.findByUserId(user.getId()).map(com.school.entity.Employee::getEmail))
                .filter(StringUtils::hasText).orElse(null);
    }

    private static String contactEmail(com.school.entity.Student s) {
        return StringUtils.hasText(s.getEmail()) ? s.getEmail() : s.getParent() == null ? null : s.getParent().getEmail();
    }

    /** Emails the set-password link again, for an account that was never used. */
    @Transactional
    public void resendActivation(Long id) {
        User user = get(id);
        if (!user.isMustChangePassword() || !user.isEnabled()) {
            throw new BusinessException("This account already has its own password. The person can use Forgot password.");
        }
        if (!passwordResets.sendActivation(user, contactEmail(user))) {
            throw new BusinessException("There is no email address on record for this person.");
        }
        auditService.log("ACTIVATION_SENT", "User", id, "Set-password link emailed to " + user.getUsername());
    }

    /**
     * Deletes a login. The person's own record (student, parent, employee) stays. An account that collected fees or
     * paid salaries can only be disabled, so those records keep the name.
     */
    @Transactional
    public void delete(Long id) {
        requireOther(id, "You cannot delete your own account.");
        User user = get(id);
        if (user.hasRole(RoleName.OWNER) && userRepository.countOthersWithRole(RoleName.OWNER.authority(), id) == 0) {
            throw new BusinessException("The last active owner cannot be deleted.");
        }
        String username = user.getUsername();
        if (userRepository.countMoneyRecords(id) > 0) {
            throw new BusinessException("'" + username + "' collected fees or paid salaries. Those records must keep the name: "
                    + "disable the account instead.");
        }
        studentRepository.findByUserId(id).ifPresent(s -> s.setUser(null));
        parentRepository.findByUserId(id).ifPresent(p -> p.setUser(null));
        employeeRepository.findByUserId(id).ifPresent(e -> e.setUser(null));
        media.removePhotoOf(user);
        userRepository.delete(user);
        userRepository.flush();
        sessions.end(id);
        auditService.log("DELETE", "User", id, "Deleted login " + username);
    }

    /** What people may change about themselves; name and roles are kept by the office. */
    @Transactional
    public void updateOwnProfile(com.school.dto.ProfileForm form) {
        String email = form.getEmail();
        String phone = form.getPhone();
        User user = currentUserService.requireCurrentUser();
        String mail = StringUtils.hasText(email) ? email.trim() : null;
        if (mail != null && userRepository.existsByEmailIgnoreCaseAndIdNot(mail, user.getId())) {
            throw new DuplicateResourceException("Email '" + mail + "' is already used by another account.");
        }
        if (mail == null ? user.getEmail() != null : !mail.equalsIgnoreCase(user.getEmail())) {
            if (form.getCurrentPassword() == null || !passwordEncoder.matches(form.getCurrentPassword(), user.getPassword())) {
                throw new BusinessException("Enter your current password to change the email address.");
            }
            user.setEmailVerified(false);
        }
        user.setEmail(mail);
        user.setPhone(StringUtils.hasText(phone) ? phone.trim() : null);
        auditService.log("UPDATE", "User", user.getId(), "Own contact details changed");
    }

    private void requireOther(Long id, String message) {
        if (currentUserService.principal().map(p -> p.getId().equals(id)).orElse(false)) {
            throw new BusinessException(message);
        }
    }

    @Transactional
    public void toggleEnabled(Long id) {
        boolean self = currentUserService.principal().map(p -> p.getId().equals(id)).orElse(false);
        if (self) {
            throw new BusinessException("You cannot disable your own account.");
        }
        User user = get(id);
        user.setEnabled(!user.isEnabled());
        if (!user.isEnabled()) {
            sessions.end(id);
        }
        auditService.log(user.isEnabled() ? "ENABLE" : "DISABLE", "User", id, user.getUsername());
    }

    /** Creates a self-registered portal account with the user's chosen username and password. */
    @Transactional
    public User createSelfRegisteredAccount(String username, String fullName, String email, RoleName role, String password) {
        String name = username.trim();
        if (userRepository.existsByUsernameIgnoreCase(name)) {
            throw new DuplicateResourceException("Username '" + name + "' is already taken.");
        }
        String mail = StringUtils.hasText(email) ? email.trim() : null;
        if (mail != null && userRepository.existsByEmailIgnoreCase(mail)) {
            throw new DuplicateResourceException("This email address is already used by another account.");
        }
        PasswordPolicy.require(password);
        Role r = roleRepository.findByName(role.authority())
                .orElseThrow(() -> new IllegalStateException("Missing role " + role));
        User user = new User();
        user.setUsername(name);
        user.setFullName(fullName);
        user.setEmail(mail);
        user.setPassword(passwordEncoder.encode(password));
        user.setEnabled(true);
        user.setRoles(new HashSet<>(List.of(r)));
        return userRepository.save(user);
    }

    private String uniqueUsername(String preferred) {
        String base = preferred.toLowerCase().replaceAll("[^a-z0-9._-]", "");
        if (base.length() < 3) {
            base = "user" + base;
        }
        String candidate = base;
        int i = 1;
        while (userRepository.existsByUsernameIgnoreCase(candidate)) {
            candidate = base + i++;
        }
        return candidate;
    }
}
