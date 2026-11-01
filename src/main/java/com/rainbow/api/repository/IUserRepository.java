package com.rainbow.api.repository;

import com.rainbow.api.entity.UserSec;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

@Repository
public interface IUserRepository extends JpaRepository<UserSec, Long> {

    Optional<UserSec> findUserEntityByUsername(String username);

    Optional<UserSec> findByUsername(String username);

    @Query("""
            select distinct u
            from UserSec u
            join u.rolesList r
            where upper(r.role) = 'STUDENT'
              and u.lastLoginAt is not null
              and u.lastLoginAt <= :inactiveBefore
              and (u.lastReminderSentAt is null or u.lastReminderSentAt <= :reminderBefore)
            """)
    List<UserSec> findInactiveStudentsForReminder(
            @Param("inactiveBefore") LocalDateTime inactiveBefore,
            @Param("reminderBefore") LocalDateTime reminderBefore
    );
}
