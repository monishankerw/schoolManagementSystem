package com.school.security;

import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.transaction.PlatformTransactionManager;
import com.school.tenancy.SchoolScope;
import com.school.tenancy.SchoolDirectory;
import com.school.repository.UserRepository;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class CustomUserDetailsService implements UserDetailsService {

    private final UserRepository userRepository;
    private final SchoolDirectory schools;
    private final TransactionTemplate readTx;

    public CustomUserDetailsService(UserRepository userRepository, SchoolDirectory schools,
                                    PlatformTransactionManager transactionManager) {
        this.schools = schools;
        this.readTx = new TransactionTemplate(transactionManager);
        this.readTx.setReadOnly(true);
        this.userRepository = userRepository;
    }

    @Override
    @Transactional(readOnly = true)
    public UserDetails loadUserByUsername(String username) {
        return userRepository.findByUsernameIgnoreCase(username.trim())
                .map(SecurityUser::new)
                .orElseThrow(() -> new UsernameNotFoundException("Invalid username or password"));
    }

    /** The account of an API token, looked up in the school written in the token. */
    public SecurityUser loadForToken(Jwt jwt) {
        if (!(jwt.getClaim(JwtConfig.CLAIM_SCHOOL_ID) instanceof Number id)
                || schools.byId(id.longValue()).filter(SchoolDirectory.Info::active).isEmpty()) {
            throw new BadCredentialsException("Sign in again");
        }
        SecurityUser user = SchoolScope.call(id.longValue(),
                () -> readTx.execute(s -> (SecurityUser) loadUserByUsername(jwt.getSubject())));
        if (!user.acceptsTokenOf(jwt.getIssuedAt())) {
            throw new BadCredentialsException("The password was changed. Sign in again");
        }
        return user;
    }
}
