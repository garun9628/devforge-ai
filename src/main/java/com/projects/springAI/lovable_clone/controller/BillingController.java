package com.projects.springAI.lovable_clone.controller;

import com.projects.springAI.lovable_clone.dto.subscription.*;
import com.projects.springAI.lovable_clone.security.AuthUtil;
import com.projects.springAI.lovable_clone.service.PaymentProcessor;
import com.projects.springAI.lovable_clone.service.PlanService;
import com.projects.springAI.lovable_clone.service.SubscriptionService;
import com.projects.springAI.lovable_clone.service.UserService;
import com.stripe.exception.EventDataObjectDeserializationException;
import com.stripe.exception.SignatureVerificationException;
import com.stripe.exception.StripeException;
import com.stripe.model.Event;
import com.stripe.model.EventDataObjectDeserializer;
import com.stripe.model.StripeObject;
import com.stripe.model.checkout.Session;
import com.stripe.net.Webhook;
import jakarta.annotation.PostConstruct;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import tools.jackson.databind.JsonNode;

import java.util.HashMap;
import java.util.Map;

@RestController
@RequiredArgsConstructor
@Slf4j
public class BillingController {
    private final SubscriptionService subscriptionService;
    private final PlanService planService;
    private final PaymentProcessor paymentProcessor;

    @Value("${stripe.webhook.secret}")
    private String stripeWebhookSecret;

    @GetMapping("/api/plans")
    public ResponseEntity<PlanResponse> getAllPlans() {
        return ResponseEntity.ok(planService.getAllActivePlans());
    }

    @GetMapping("/api/me/subscriptions")
    public ResponseEntity<SubscriptionResponse> getMySubscription() {
        return ResponseEntity.ok(subscriptionService.getCurrentSubscription());
    }

    @PostMapping("/api/payments/checkout")
    public ResponseEntity<CheckoutResponse> createCheckout(
            @RequestBody CheckoutRequest request
    ) {
        return ResponseEntity.ok(paymentProcessor.createCheckoutSessionUrl(request));
    }

    @PostMapping("/api/payments/portal")
    public ResponseEntity<PortalResponse> openCustomerPortal() {
        return ResponseEntity.ok(paymentProcessor.openCustomerPortal());
    }

    @PostMapping("/webhooks/payment")
    public ResponseEntity<String> handleWebhookPayments(
            @RequestBody String payload,
            @RequestHeader("Stripe-Signature")  String signatureHeader
    ) {
        Event event;
        // Step 1: Verify webhook signature and construct event
        try {
            event = Webhook.constructEvent(payload, signatureHeader, stripeWebhookSecret);
        }  catch (SignatureVerificationException e) {
            System.err.println("Invalid Stripe webhook signature: " + e.getMessage());
            return ResponseEntity.badRequest().body("Invalid Stripe signature");
        }

        //
        EventDataObjectDeserializer dataObjectDeserializer = event.getDataObjectDeserializer();
        StripeObject stripeObject = null;
        JsonNode rawObject = null;

        if (dataObjectDeserializer.getObject().isPresent()) {
            stripeObject = dataObjectDeserializer.getObject().get();
        } else {
            // Deserialization failed, probably due to an API version mismatch.
            // Fallback - Try unsafe deserialization
            try {

                stripeObject = dataObjectDeserializer.deserializeUnsafe();
                if(stripeObject == null) {
                    log.warn("Failed to deserialize webhook object for event: {}", event.getType());
                    return ResponseEntity.ok().build();
                }

            } catch (EventDataObjectDeserializationException e) {
                log.error("Unsafe deserialization failed for event {}: {}", event.getType(), e.getMessage());
                return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body("Unsafe deserialization failed");
                // Step 4: Final fallback - Read original JSON

            }
        }

        // Handle the event
        // Extract metadata only if it's a Checkout Session
        Map<String, String> metadata = new HashMap<>();
        if(stripeObject instanceof Session session) {
            metadata = session.getMetadata();
        }

        //pass to your processor
        paymentProcessor.handleWebhookEvent(event.getType(), stripeObject, metadata);

        return ResponseEntity.ok().build();
    }
}
