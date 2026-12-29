package com.school;

import com.school.repository.RoleRepository;
import com.school.repository.UserRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;

import static org.assertj.core.api.Assertions.assertThat;

/** Boots the full application on H2: Flyway migrations run and Hibernate validates every entity against them. */
@SpringBootTest
@ActiveProfiles("test")
class SchoolApplicationIT {

    @Autowired
    private RoleRepository roleRepository;

    @Autowired
    private UserRepository userRepository;

    @Test
    void contextLoadsAndSchemaMatchesEntities() {
        assertThat(roleRepository.count()).isEqualTo(9);
        assertThat(userRepository.findByUsernameIgnoreCase("admin")).isPresent();
    }
}
