package com.school.security;

import com.school.entity.User;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.UserDetails;

import java.io.Serial;
import java.io.Serializable;
import java.util.Collection;
import java.util.List;

/** Authenticated principal stored in the HTTP session. Holds only immutable, serializable data. */
public class SecurityUser implements UserDetails, Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    private final Long id;
    private final Long schoolId;
    private final String username;
    private final String password;
    private final String fullName;
    private final boolean enabled;
    private final boolean locked;
    private final boolean mustChangePassword;
    private final java.time.LocalDateTime credentialsChangedAt;
    private final List<SimpleGrantedAuthority> authorities;
    /** Set while the administrator works inside a school: the administrator's own sign-in, to go back to. */
    private final SecurityUser administrator;

    public SecurityUser(User user) {
        this.id = user.getId();
        this.schoolId = user.getSchoolId();
        this.username = user.getUsername();
        this.password = user.getPassword();
        this.fullName = user.getFullName();
        this.enabled = user.isEnabled();
        this.credentialsChangedAt = user.getCredentialsChangedAt();
        this.locked = user.isLocked();
        this.mustChangePassword = user.isMustChangePassword();
        this.authorities = user.getRoles().stream().map(r -> new SimpleGrantedAuthority(r.getName())).toList();
        this.administrator = null;
    }

    private SecurityUser(SecurityUser administrator, Long schoolId) {
        this.id = administrator.id;
        this.schoolId = schoolId;
        this.username = administrator.username;
        this.password = null;
        this.fullName = administrator.fullName;
        this.enabled = administrator.enabled;
        this.credentialsChangedAt = null;
        this.locked = false;
        this.mustChangePassword = false;
        this.authorities = List.of(new SimpleGrantedAuthority("ROLE_OWNER"));
        this.administrator = administrator;
    }

    /** The administrator as owner of one school. Not a SUPER_ADMIN meanwhile, so the two sets of pages never mix. */
    public SecurityUser visiting(Long visitedSchoolId) {
        if (!hasRole("SUPER_ADMIN")) {
            throw new IllegalStateException("Only the administrator can open a school");
        }
        return new SecurityUser(this, visitedSchoolId);
    }

    /** The account itself belongs to no school then: records of the school must not point to it. */
    public boolean isVisiting() {
        return administrator != null;
    }

    public SecurityUser getAdministrator() {
        return administrator;
    }

    public Long getId() {
        return id;
    }

    /** The school this account belongs to; the administrator belongs to the platform row. */
    public Long getSchoolId() {
        return schoolId;
    }

    public String getFullName() {
        return fullName;
    }

    public boolean hasRole(String role) {
        String authority = role.startsWith("ROLE_") ? role : "ROLE_" + role;
        return authorities.stream().anyMatch(a -> a.getAuthority().equals(authority));
    }

    /** True for Student/Parent accounts that only use the portal. */
    public boolean isPortalUser() {
        return (hasRole("STUDENT") || hasRole("PARENT")) && authorities.size() == 1;
    }

    /** Comma separated role names without prefix, for display. */
    public String getRoleNames() {
        if (isVisiting()) {
            return "Administrator";
        }
        return String.join(", ", authorities.stream()
                .map(a -> a.getAuthority().replace("ROLE_", ""))
                .map(r -> r.equals("SUPER_ADMIN") ? "Administrator" : r.charAt(0) + r.substring(1).toLowerCase())
                .toList());
    }

    public String getInitials() {
        String[] parts = fullName == null ? new String[0] : fullName.trim().split("\\s+");
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < parts.length && sb.length() < 2; i++) {
            if (!parts[i].isEmpty()) {
                sb.append(Character.toUpperCase(parts[i].charAt(0)));
            }
        }
        return sb.toString();
    }

    @Override
    public Collection<? extends GrantedAuthority> getAuthorities() {
        return authorities;
    }

    @Override
    public String getPassword() {
        return password;
    }

    @Override
    public String getUsername() {
        return username;
    }

    @Override
    public boolean isAccountNonLocked() {
        return !locked;
    }

    /** False for an API token that is older than the current password. Tokens carry whole seconds. */
    boolean acceptsTokenOf(java.time.Instant issuedAt) {
        return credentialsChangedAt == null || issuedAt == null || !issuedAt.isBefore(credentialsChangedAt
                .truncatedTo(java.time.temporal.ChronoUnit.SECONDS).atZone(java.time.ZoneId.systemDefault()).toInstant());
    }

    /** One account is one principal, however often it signs in: the limit of sessions counts on it. */
    @Override
    public boolean equals(Object o) {
        return this == o || o instanceof SecurityUser other && id != null && id.equals(other.id);
    }

    @Override
    public int hashCode() {
        return java.util.Objects.hashCode(id);
    }

    /** Signed in with a temporary password: only the change-password page is open. */
    public boolean isMustChangePassword() {
        return mustChangePassword;
    }

    @Override
    public boolean isEnabled() {
        return enabled;
    }
}
