package com.projects.springAI.lovable_clone.config;

import com.stripe.StripeClient;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class PaymentConfig {

    @Bean
    public StripeClient stripeClient(
            @Value("${stripe.api.secret}") String stripeSecretKey) {

        return StripeClient.builder()
                .setApiKey(stripeSecretKey)
                .build();
    }
}
