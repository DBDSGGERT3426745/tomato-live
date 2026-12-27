package com.tomato_live.tomato_live.controller;

import com.tomato_live.tomato_live.entity.Customer;
import com.tomato_live.tomato_live.entity.Rider;
import com.tomato_live.tomato_live.entity.RiderOffer;
import com.tomato_live.tomato_live.entity.UserRole;

import com.tomato_live.tomato_live.repository.CustomerRepository;
import com.tomato_live.tomato_live.repository.RiderRepository;
import com.tomato_live.tomato_live.repository.RiderOfferRepository;

import com.tomato_live.tomato_live.service.RiderService;
import com.tomato_live.tomato_live.service.DispatchService;

import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDateTime;
import java.util.List;

@RestController
@RequestMapping("/api/riders")
public class RiderController {

    private final RiderService riderService;
    private final RiderRepository riderRepository;
    private final CustomerRepository customerRepository;
    private final RiderOfferRepository riderOfferRepository;
    private final DispatchService dispatchService;

    public RiderController(
            RiderService riderService,
            RiderRepository riderRepository,
            CustomerRepository customerRepository,
            RiderOfferRepository riderOfferRepository,
            DispatchService dispatchService) {

        this.riderService = riderService;
        this.riderRepository = riderRepository;
        this.customerRepository = customerRepository;
        this.riderOfferRepository = riderOfferRepository;
        this.dispatchService = dispatchService;
    }

    // DTO for safe RiderOffer response
    public record RiderOfferResponse(
            Long offerId,
            Long orderId,
            Long riderId,
            String status,
            LocalDateTime expiresAt,
            LocalDateTime createdAt
    ) {}

    @PostMapping
    public Rider createRider(@RequestBody Rider rider) {

        if (rider.getAccount() == null
                || rider.getAccount().getId() == null) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Rider account ID is required");
        }

        Customer account = customerRepository.findById(
                rider.getAccount().getId()
        ).orElseThrow(() -> new ResponseStatusException(
                HttpStatus.NOT_FOUND,
                "Account not found"));

        if (account.getRole() != UserRole.RIDER) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Account must have RIDER role");
        }

        rider.setAccount(account);
        return riderService.createRider(rider);
    }

    @GetMapping
    public List<Rider> getAllRiders() {
        return riderService.getAllRiders();
    }

    @GetMapping("/available")
    public List<Rider> getAvailableRiders() {
        return riderService.getAvailableRiders();
    }

    // Get pending offers for rider
    @GetMapping("/{riderId}/offers")
    public List<RiderOfferResponse> getPendingOffers(
            @PathVariable Long riderId,
            @AuthenticationPrincipal String email) {

        verifyRiderAccess(riderId, email);

        return riderOfferRepository
                .findByRider_IdAndStatusOrderByCreatedAtDesc(
                        riderId, "PENDING")
                .stream()
                .map(offer -> new RiderOfferResponse(
                        offer.getId(),
                        offer.getOrder().getId(),
                        offer.getRider().getId(),
                        offer.getStatus(),
                        offer.getExpiresAt(),
                        offer.getCreatedAt()
                ))
                .toList();
    }

    @PatchMapping("/{id}/location")
    public Rider updateRiderLocation(
            @PathVariable Long id,
            @RequestParam Double latitude,
            @RequestParam Double longitude,
            @AuthenticationPrincipal String email) {

        verifyRiderAccess(id, email);

        if (latitude == null || longitude == null
                || latitude < -90 || latitude > 90
                || longitude < -180 || longitude > 180) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Invalid coordinates");
        }

        return riderService.updateRiderLocation(
                id, latitude, longitude);
    }

    @PatchMapping("/{id}/availability")
    public Rider updateRiderAvailability(
            @PathVariable Long id,
            @RequestParam boolean available,
            @AuthenticationPrincipal String email) {

        verifyRiderAccess(id, email);

        return riderService.updateRiderAvailability(id, available);
    }

    @GetMapping("/nearest/restaurant/{restaurantId}")
    public Rider findNearestRiderToRestaurant(
            @PathVariable Long restaurantId) {

        return riderService.findNearestRiderToRestaurant(restaurantId);
    }

    // Accept rider offer
    @PostMapping("/{riderId}/offers/{offerId}/accept")
    public RiderOfferResponse acceptRiderOffer(
            @PathVariable Long riderId,
            @PathVariable Long offerId,
            @AuthenticationPrincipal String email) {

        verifyRiderAccess(riderId, email);

        RiderOffer offer = riderOfferRepository.findById(offerId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Offer not found"));

        if (!offer.getRider().getId().equals(riderId)) {
            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN,
                    "This offer does not belong to you");
        }

        RiderOffer result = dispatchService.acceptOffer(offerId);

        if (!"ACCEPTED".equals(result.getStatus())) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Offer expired or is no longer available");
        }

        return new RiderOfferResponse(
                result.getId(),
                result.getOrder().getId(),
                result.getRider().getId(),
                result.getStatus(),
                result.getExpiresAt(),
                result.getCreatedAt()
        );
    }

    private void verifyRiderAccess(Long riderId, String email) {

        Customer user = customerRepository.findByEmail(email)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.UNAUTHORIZED,
                        "User not found"));

        if (user.getRole() == UserRole.ADMIN) {
            return;
        }

        Rider rider = riderRepository.findById(riderId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Rider not found"));

        if (rider.getAccount() == null
                || !rider.getAccount().getId().equals(user.getId())) {

            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN,
                    "You can only update your own rider account");
        }
    }
}
