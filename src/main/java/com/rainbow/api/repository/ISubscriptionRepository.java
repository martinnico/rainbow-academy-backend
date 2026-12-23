package com.rainbow.api.repository;

import com.rainbow.api.entity.Subscription;
import com.rainbow.api.entity.SubscriptionPlanType;
import com.rainbow.api.entity.SubscriptionStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.time.LocalDate;
import java.util.Collection;
import java.util.List;

@Repository
public interface ISubscriptionRepository extends JpaRepository<Subscription, Long> {
    List<Subscription> findByStudentId(Long studentId);
    void deleteByCourseId(Long courseId);
    boolean existsByStudentIdAndCourseIdAndStatusAndEndDateGreaterThanEqual(
            Long studentId,
            Long courseId,
            SubscriptionStatus status,
            LocalDate endDate
    );
    boolean existsByStudentIdAndStatusAndEndDateGreaterThanEqualAndPlanTypeIn(
            Long studentId,
            SubscriptionStatus status,
            LocalDate endDate,
            Collection<SubscriptionPlanType> planTypes
    );
    boolean existsByStudentIdAndStatusAndEndDateGreaterThanEqualAndPlanType(
            Long studentId,
            SubscriptionStatus status,
            LocalDate endDate,
            SubscriptionPlanType planType
    );
}
