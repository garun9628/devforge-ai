package com.projects.springAI.lovable_clone.service;

import com.projects.springAI.lovable_clone.dto.subscription.PlanLimitsResponse;
import com.projects.springAI.lovable_clone.dto.subscription.UsageTodayResponse;

public interface UsageService {
//    UsageTodayResponse getTodayUsageOfUser(Long userId);
//
//    PlanLimitsResponse getCurrentSubscriptionOfUser(Long userId);

    void recordTokenUsage(Long userId, int actualTokens);
    void checkDailyTokensUsage();
}
