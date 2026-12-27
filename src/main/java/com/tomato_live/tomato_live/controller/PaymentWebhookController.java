
package com.tomato_live.tomato_live.controller;

import com.tomato_live.tomato_live.service.PaymentWebhookService;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping("/api/payments")
public class PaymentWebhookController {

    private final PaymentWebhookService paymentWebhookService;

    public PaymentWebhookController(
            PaymentWebhookService paymentWebhookService) {
        this.paymentWebhookService = paymentWebhookService;
    }

    @PostMapping("/webhook")
    public ResponseEntity<?> handleWebhook(
            @RequestBody String payload,
            @RequestHeader(
                    value = "X-Payment-Signature",
                    required = false
            ) String signature) {

        if (!paymentWebhookService.verifySignature(payload, signature)) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                    .body(Map.of("error", "Invalid webhook signature"));
        }

        try {
            String result =
                    paymentWebhookService.processWebhook(payload);

            return ResponseEntity.ok(Map.of(
                    "status", result
            ));

        } catch (IllegalArgumentException exception) {
            return ResponseEntity.badRequest()
                    .body(Map.of("error", exception.getMessage()));

        } catch (Exception exception) {
            return ResponseEntity.internalServerError()
                    .body(Map.of("error", "Webhook processing failed"));
        }
    }
}

