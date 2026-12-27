package com.tomato_live.tomato_live.repository;

import com.tomato_live.tomato_live.entity.PaymentWebhookEvent;
import org.springframework.data.jpa.repository.JpaRepository;

public interface PaymentWebhookEventRepository
        extends JpaRepository<PaymentWebhookEvent, Long> {

    boolean existsByProviderEventId(String providerEventId);
}
