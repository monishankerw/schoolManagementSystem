package com.school.repository;

import com.school.entity.User;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

public interface UserRepository extends JpaRepository<User, Long> {

    Optional<User> findByUsernameIgnoreCase(String username);

    boolean existsByUsernameIgnoreCase(String username);

    Optional<User> findByEmailIgnoreCase(String email);

    boolean existsByEmailIgnoreCase(String email);

    boolean existsByEmailIgnoreCaseAndIdNot(String email, Long id);

    @Query("select u from User u where (:q is null or lower(u.username) like lower(concat('%', :q, '%')) "
            + "or lower(u.fullName) like lower(concat('%', :q, '%')) or lower(u.email) like lower(concat('%', :q, '%')))")
    Page<User> search(@Param("q") String q, Pageable pageable);

    @Query("select distinct u from User u join u.roles r where r.name = :role order by u.username")
    List<User> findByRoleName(@Param("role") String role);

    @Query("select distinct u from User u join u.roles r where r.name in :roles and u.enabled = true")
    List<User> findActiveByRoleNames(@Param("roles") List<String> roles);

    /** Counts a wrong password; the limit-th one locks the account and starts a new count. */
    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("update User u set u.lockedUntil = case when u.failedLogins + 1 >= :limit then :until else u.lockedUntil end, "
            + "u.failedLogins = case when u.failedLogins + 1 >= :limit then 0 else u.failedLogins + 1 end "
            + "where lower(u.username) = lower(:username) and (u.lockedUntil is null or u.lockedUntil <= :now)")
    int countFailedLogin(@Param("username") String username, @Param("limit") int limit,
                         @Param("until") LocalDateTime until, @Param("now") LocalDateTime now);

    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("update User u set u.failedLogins = 0, u.lockedUntil = null where u.id = :id")
    int unlock(@Param("id") Long id);

    /** One row [photo url, unread notifications] for the top of every page. */
    @Query("select u.photoUrl, (select count(n) from Notification n where n.user.id = u.id and n.seen = false) "
            + "from User u where u.id = :id")
    List<Object[]> findHeader(@Param("id") Long id);

    /** Fees collected and salaries paid by this account. */
    @Query("select (select count(f) from FeePayment f where f.collectedBy.id = :id) "
            + "+ (select count(s) from SalaryPayment s where s.paidBy.id = :id) from User u where u.id = :id")
    long countMoneyRecords(@Param("id") Long id);

    @Query("select count(distinct u) from User u join u.roles r where r.name = :role and u.enabled = true and u.id <> :except")
    long countOthersWithRole(@Param("role") String role, @Param("except") Long except);

    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("update User u set u.lastLoginAt = :at, u.failedLogins = 0, u.lockedUntil = null where u.id = :id")
    int updateLastLogin(@Param("id") Long id, @Param("at") LocalDateTime at);
}
