package com.projects.springAI.lovable_clone.service.impl;

import com.projects.springAI.lovable_clone.dto.subscription.CheckoutRequest;
import com.projects.springAI.lovable_clone.dto.subscription.CheckoutResponse;
import com.projects.springAI.lovable_clone.dto.subscription.PortalResponse;
import com.projects.springAI.lovable_clone.dto.subscription.SubscriptionResponse;
import com.projects.springAI.lovable_clone.entity.Plan;
import com.projects.springAI.lovable_clone.entity.Subscription;
import com.projects.springAI.lovable_clone.entity.User;
import com.projects.springAI.lovable_clone.enums.SubscriptionStatus;
import com.projects.springAI.lovable_clone.error.ResourceNotFoundException;
import com.projects.springAI.lovable_clone.mapper.SubscriptionMapper;
import com.projects.springAI.lovable_clone.repository.PlanRespository;
import com.projects.springAI.lovable_clone.repository.ProjectMemberRepository;
import com.projects.springAI.lovable_clone.repository.SubscriptionRepository;
import com.projects.springAI.lovable_clone.repository.UserRepository;
import com.projects.springAI.lovable_clone.security.AuthUtil;
import com.projects.springAI.lovable_clone.service.SubscriptionService;
import jakarta.persistence.SecondaryTable;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import lombok.experimental.FieldDefaults;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.Set;

@Service
@RequiredArgsConstructor
@FieldDefaults(makeFinal = true, level = AccessLevel.PRIVATE)
@Slf4j
public class SubscriptionServiceImpl implements SubscriptionService {

    AuthUtil authUtil;
    SubscriptionRepository subscriptionRepository;
    SubscriptionMapper subscriptionMapper;
    UserRepository userRepository;
    PlanRespository planRespository;
    ProjectMemberRepository projectMemberRepository;

    Integer FREE_TIER_PROJECTS_ALLOWED = 100;

    @Override
    public SubscriptionResponse getCurrentSubscription() {
        Long userId = authUtil.getCurrentUserId();

//        var currentSubscription =  subscriptionRepository.findByUserIdAndStatusIn(userId, Set.of(
//                SubscriptionStatus.ACTIVE, SubscriptionStatus.TRIALING,
//                SubscriptionStatus.PAST_DUE
//        )).orElseThrow(() -> new IllegalStateException(
//                "No active subscription found for user: " + userId
//        ));
//
//        if (currentSubscription.getPlan() == null) {
//            throw new IllegalStateException(
//                    "Subscription does not have an associated plan"
//            );
//        }
//
//        return subscriptionMapper.toSubscriptionResponse(currentSubscription);
        return subscriptionRepository.findByUserIdAndStatusIn(
                        userId,
                        Set.of(
                                SubscriptionStatus.ACTIVE,
                                SubscriptionStatus.TRIALING,
                                SubscriptionStatus.PAST_DUE
                        )
                )
                .map(subscriptionMapper::toSubscriptionResponse)
                .orElseGet(() -> new SubscriptionResponse(
                        null,
                        "NONE",
                        null,
                        0L
                ));
    }

    @Override
    public void activateSubscription(Long userId, Long planId, String subscriptionId, String customerId) {
        boolean exists = subscriptionRepository.existsByStripeSubscriptionId(subscriptionId);
        if(exists) return;

        User user = getUser(userId);
        Plan plan = getPlan(planId);

        Subscription subscription = Subscription.builder()
                .user(user)
                .plan(plan)
                .stripeSubscriptionId(subscriptionId)
                .status(SubscriptionStatus.INCOMPLETE)
                .build();

        subscriptionRepository.save(subscription);

    }

    @Override
    public void updateSubscription(String gatewaySubscriptionId,
                                   SubscriptionStatus status,
                                   Instant periodStart,
                                   Instant periodEnd,
                                   Boolean cancelAtPeriodEnd,
                                   Long planId) {

        Subscription subscription = getSubscription(gatewaySubscriptionId);

        boolean hasSubscriptionUpdated = false;

        if(status != null && status != subscription.getStatus()) {
            subscription.setStatus(status);
            hasSubscriptionUpdated = true;
        }

        if(periodStart != null && periodStart.equals(subscription.getCurrentPeriodStart())) {
            subscription.setCurrentPeriodStart(periodStart);
            hasSubscriptionUpdated = true;
        }

        if(periodEnd != null && periodEnd.equals(subscription.getCurrentPeriodEnd())) {
            subscription.setCurrentPeriodEnd(periodEnd);
            hasSubscriptionUpdated = true;
        }

        if(cancelAtPeriodEnd != null && cancelAtPeriodEnd != subscription.getCancelAtPeriodEnd()) {
            subscription.setCurrentPeriodEnd(null);
            hasSubscriptionUpdated = true;
        }

        if(planId != null && !planId.equals(subscription.getPlan().getId())) {
            Plan newPlan = getPlan(planId);
            subscription.setPlan(newPlan);
            hasSubscriptionUpdated = true;
        }

        // No explicit save() is required because subscription is a managed entity
        // within the current @Transactional persistence context.
        // JPA dirty checking automatically detects the changes and persists them
        // when the transaction commits, Hibernate flushes the changes to the database.
        // subscriptionRepository.save(subscription); -- No need to write.

        // If we don't have to rely on @Transaction, then we can do like this to check logs and if any changes in subscription then save it to the DB.
        if(hasSubscriptionUpdated) {
            log.debug("Subscription has been updated: {}", gatewaySubscriptionId);
            subscriptionRepository.save(subscription);
        }
    }

    @Override
    public void cancelSubscription(String gatewaySubscriptionId) {
        Subscription subscription = getSubscription(gatewaySubscriptionId);
        subscription.setStatus(SubscriptionStatus.CANCELLED);
        subscriptionRepository.save(subscription);
    }

    @Override
    public void renewSubscriptionPeriod(String gatewaySubscriptionId, Instant periodStart, Instant periodEnd) {
        Subscription subscription = getSubscription(gatewaySubscriptionId);

        Instant newStart = periodStart != null ? periodStart : subscription.getCurrentPeriodEnd();
        subscription.setCurrentPeriodStart(newStart);
        subscription.setCurrentPeriodEnd(periodEnd);

        if(subscription.getStatus() == SubscriptionStatus.PAST_DUE || subscription.getStatus() == SubscriptionStatus.INCOMPLETE) {
            subscription.setStatus(SubscriptionStatus.ACTIVE);
        }

        subscriptionRepository.save(subscription);

    }

    @Override
    public void markSubscriptionPastDue(String subscriptionId) {
        Subscription subscription = getSubscription(subscriptionId);

        if(subscription.getStatus() == SubscriptionStatus.PAST_DUE) {
            log.debug("Subscription is already PastDue, gatewaySubscriptionId: {}", subscriptionId);
            return;
        }

        subscription.setStatus(SubscriptionStatus.PAST_DUE);
        subscriptionRepository.save(subscription);

        //Notify user by email
    }

    @Override
    public boolean canCreateNewProject() {
        Long userId = authUtil.getCurrentUserId();
        SubscriptionResponse currentSubscription = getCurrentSubscription();

        int countOfOwnedProjects = projectMemberRepository.countProjectOwnedByUser(userId);

        if(currentSubscription.plan() == null) {
            return countOfOwnedProjects < FREE_TIER_PROJECTS_ALLOWED;
        }
        return countOfOwnedProjects < currentSubscription.plan().maxProjects();
    }

    // <----------------------------------------------------> UTILITY METHODS <--------------------------------------------------------->

    private User getUser(Long userId) {
        return userRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("User", userId.toString()));
    }

    private Plan getPlan(Long planId) {
        return planRespository.findById(planId)
                .orElseThrow(() -> new ResourceNotFoundException("Plan", planId.toString()));
    }

    private Subscription getSubscription(String gatewaySubscriptionId) {
        return subscriptionRepository.findByStripeSubscriptionId(gatewaySubscriptionId).orElseThrow(() ->
                new ResourceNotFoundException("Subscription",  gatewaySubscriptionId));
    }
}
