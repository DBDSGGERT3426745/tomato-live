package com.tomato_live.tomato_live.Dto;

public record EtaResponse(
        Long orderId,
        String status,
        Integer preparationMinutesRemaining,
        Integer deliveryMinutes,
        Integer totalEtaMinutes
) {
}
