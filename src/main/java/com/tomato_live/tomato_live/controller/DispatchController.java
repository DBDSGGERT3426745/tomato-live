
package com.tomato_live.tomato_live.controller;

import com.tomato_live.tomato_live.entity.RiderOffer;
import com.tomato_live.tomato_live.service.DispatchService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDateTime;
import java.util.Map;

@RestController
@RequestMapping("/api/dispatch")
public class DispatchController {

    private final DispatchService dispatchService;

    public DispatchController(DispatchService dispatchService) {
        this.dispatchService = dispatchService;
    }

    @PostMapping("/{orderId}")
    public ResponseEntity<?> dispatch(@PathVariable Long orderId) {

        RiderOffer offer = dispatchService.dispatch(orderId);

        if (offer == null) {
            return ResponseEntity.ok(
                    Map.of("message", "No available rider found for this order")
            );
        }

        return ResponseEntity.ok(
                Map.of(
                        "message", "Rider offer created successfully",
                        "offerId", offer.getId(),
                        "orderId", orderId,
                        "riderId", offer.getRider().getId(),
                        "status", offer.getStatus(),
                        "expiresAt", offer.getExpiresAt()
                )
        );
    }
}
