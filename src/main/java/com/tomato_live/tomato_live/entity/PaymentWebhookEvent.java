package com.tomato_live.tomato_live.entity;

import jakarta.persistence.*;
import java.time.LocalDateTime;

@Entity
@Table(
        name = "payment_webhook_events",
        uniqueConstraints = {
                @UniqueConstraint(
                        name = "uk_payment_webhook_event_id",
                        columnNames = "provider_event_id"
                )
        }
)
public class PaymentWebhookEvent {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "provider_event_id", nullable = false, unique = true)
    private String providerEventId;

    @Column(nullable = false)
    private LocalDateTime receivedAt;

    @PrePersist
    public void onCreate() {
        receivedAt = LocalDateTime.now();
    }

    public Long getId() {
        return id;
    }

    public String getProviderEventId() {
        return providerEventId;
    }

    public void setProviderEventId(String providerEventId) {
        this.providerEventId = providerEventId;
    }

    public LocalDateTime getReceivedAt() {
        return receivedAt;
    }
}
