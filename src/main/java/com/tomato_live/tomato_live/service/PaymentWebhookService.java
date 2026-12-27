
package com.tomato_live.tomato_live.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.tomato_live.tomato_live.entity.Order;
import com.tomato_live.tomato_live.entity.PaymentStatus;
import com.tomato_live.tomato_live.entity.PaymentWebhookEvent;
import com.tomato_live.tomato_live.repository.OrderRepository;
import com.tomato_live.tomato_live.repository.PaymentWebhookEventRepository;

import jakarta.persistence.EntityNotFoundException;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.HexFormat;

@Service
public class PaymentWebhookService {

    private final OrderRepository orderRepository;
    private final PaymentWebhookEventRepository eventRepository;
    private final ObjectMapper objectMapper = new ObjectMapper();

    @Value("${payment.webhook.secret}")
    private String webhookSecret;

    public PaymentWebhookService(
            OrderRepository orderRepository,
            PaymentWebhookEventRepository eventRepository) {
        this.orderRepository = orderRepository;
        this.eventRepository = eventRepository;

    }

    public boolean verifySignature(String payload, String signature) {
        try {
            if (signature == null || signature.isBlank()) {
                return false;
            }

            Mac mac = Mac.getInstance("HmacSHA256");

            SecretKeySpec key = new SecretKeySpec(
                    webhookSecret.getBytes(StandardCharsets.UTF_8),
                    "HmacSHA256"
            );

            mac.init(key);

            byte[] expected = mac.doFinal(
                    payload.getBytes(StandardCharsets.UTF_8)
            );

            byte[] actual = HexFormat.of().parseHex(signature);

            return MessageDigest.isEqual(expected, actual);

        } catch (Exception exception) {
            return false;
        }
    }

    @Transactional
    public String processWebhook(String payload) throws Exception {

        JsonNode json = objectMapper.readTree(payload);

        String eventId = json.path("eventId").asText();
        Long orderId = json.path("orderId").asLong();
        String paymentStatus = json.path("status").asText();
        String paymentReference = json.path("paymentReference").asText();

        if (eventId.isBlank() || orderId == 0
                || paymentStatus.isBlank()) {
            throw new IllegalArgumentException("Invalid webhook payload");
        }

        if (eventRepository.existsByProviderEventId(eventId)) {
            return "DUPLICATE";
        }

        PaymentWebhookEvent event = new PaymentWebhookEvent();
        event.setProviderEventId(eventId);

        try {
            eventRepository.saveAndFlush(event);
        } catch (DataIntegrityViolationException exception) {
            return "DUPLICATE";
        }

        Order order = orderRepository.findByIdForUpdate(orderId)
                .orElseThrow(() ->
                        new EntityNotFoundException("Order not found"));

        if ("SUCCESS".equalsIgnoreCase(paymentStatus)) {

            if (order.getPaymentStatus() == PaymentStatus.SUCCESS) {
                return "ALREADY_PAID";
            }

            order.setPaymentStatus(PaymentStatus.SUCCESS);
            order.setPaymentReference(paymentReference);

        } else if ("FAILED".equalsIgnoreCase(paymentStatus)) {

            if (order.getPaymentStatus() != PaymentStatus.SUCCESS) {
                order.setPaymentStatus(PaymentStatus.FAILED);
            }

        } else {
            throw new IllegalArgumentException(
                    "Unsupported payment status"
            );
        }

        orderRepository.save(order);

        return "PROCESSED";
    }
}

