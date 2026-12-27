
package com.tomato_live.tomato_live.service;

import com.tomato_live.tomato_live.entity.Order;
import com.tomato_live.tomato_live.entity.OrderStatus;
import com.tomato_live.tomato_live.entity.Rider;
import com.tomato_live.tomato_live.entity.RiderOffer;

import com.tomato_live.tomato_live.repository.OrderRepository;
import com.tomato_live.tomato_live.repository.RiderOfferRepository;
import com.tomato_live.tomato_live.repository.RiderRepository;

import jakarta.persistence.EntityNotFoundException;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;

@Service
public class DispatchService {

    private final OrderRepository orderRepository;
    private final RiderRepository riderRepository;
    private final RiderOfferRepository riderOfferRepository;

    @Value("${dispatch.radius-km:15}")
    private double radiusKm;

    private static final long OFFER_EXPIRY_SECONDS = 30;

    public DispatchService(
            OrderRepository orderRepository,
            RiderRepository riderRepository,
            RiderOfferRepository riderOfferRepository) {

        this.orderRepository = orderRepository;
        this.riderRepository = riderRepository;
        this.riderOfferRepository = riderOfferRepository;
    }

    // Start rider dispatch for a READY order
    @Transactional
    public RiderOffer dispatch(Long orderId) {

        Order order = orderRepository.findByIdForUpdate(orderId)
                .orElseThrow(() ->
                        new EntityNotFoundException("Order not found: " + orderId));

        if (order.getStatus() != OrderStatus.READY
                || order.getRider() != null) {
            return null;
        }

        return offerNextRider(order);
    }

    // Find nearest eligible rider and create an offer
    private RiderOffer offerNextRider(Order order) {

        if (order.getRestaurant() == null
                || order.getRestaurant().getLatitude() == null
                || order.getRestaurant().getLongitude() == null) {
            return null;
        }

        Rider nearestRider = riderRepository.findNearestAvailableRider(
                order.getRestaurant().getLatitude(),
                order.getRestaurant().getLongitude(),
                radiusKm,
                order.getId()
        ).orElse(null);

        if (nearestRider == null) {
            return null;
        }

        RiderOffer offer = new RiderOffer();

        offer.setOrder(order);
        offer.setRider(nearestRider);
        offer.setStatus("PENDING");
        offer.setExpiresAt(
                LocalDateTime.now().plusSeconds(OFFER_EXPIRY_SECONDS)
        );

        return riderOfferRepository.save(offer);
    }

    // Rider accepts an offer
    @Transactional
    public RiderOffer acceptOffer(Long offerId) {

        RiderOffer offer = riderOfferRepository.findById(offerId)
                .orElseThrow(() ->
                        new EntityNotFoundException("Offer not found"));

        Order order = orderRepository.findByIdForUpdate(
                offer.getOrder().getId()
        ).orElseThrow(() ->
                new EntityNotFoundException("Order not found"));

        LocalDateTime now = LocalDateTime.now();

        // Offer is already processed
        if (!"PENDING".equals(offer.getStatus())) {
            return offer;
        }

        // Offer expired
        if (!offer.getExpiresAt().isAfter(now)) {

            offer.setStatus("EXPIRED");
            riderOfferRepository.save(offer);

            if (order.getStatus() == OrderStatus.READY
                    && order.getRider() == null) {
                offerNextRider(order);
            }

            return offer;
        }

        // Order is no longer available
        if (order.getStatus() != OrderStatus.READY
                || order.getRider() != null) {

            offer.setStatus("EXPIRED");
            riderOfferRepository.save(offer);

            return offer;
        }

        // Lock and verify rider availability
        Rider rider = riderRepository.findAvailableRiderByIdForUpdate(
                offer.getRider().getId()
        );

        if (rider == null) {

            offer.setStatus("EXPIRED");
            riderOfferRepository.save(offer);

            offerNextRider(order);

            return offer;
        }

        // Assign rider to order
        order.setRider(rider);
        rider.setAvailable(false);
        offer.setStatus("ACCEPTED");

        orderRepository.save(order);
        riderRepository.save(rider);
        riderOfferRepository.save(offer);

        // Expire all other pending offers for this order
        List<RiderOffer> otherOffers =
                riderOfferRepository.findByOrder_Id(order.getId());

        for (RiderOffer other : otherOffers) {

            if (!other.getId().equals(offer.getId())
                    && "PENDING".equals(other.getStatus())) {

                other.setStatus("EXPIRED");
                riderOfferRepository.save(other);
            }
        }

        return offer;
    }

    // Automatically expire offers every second
    @Scheduled(fixedDelay = 1000)
    @Transactional
    public void expireOffers() {

        LocalDateTime now = LocalDateTime.now();

        List<RiderOffer> expiredOffers =
                riderOfferRepository.findByStatusAndExpiresAtLessThanEqual(
                        "PENDING",
                        now
                );

        for (RiderOffer offer : expiredOffers) {

            Order order = orderRepository.findByIdForUpdate(
                    offer.getOrder().getId()
            ).orElse(null);

            if (order == null) {
                offer.setStatus("EXPIRED");
                riderOfferRepository.save(offer);
                continue;
            }

            // Recheck status and expiry after acquiring the order lock
            if (!"PENDING".equals(offer.getStatus())
                    || offer.getExpiresAt().isAfter(LocalDateTime.now())) {
                continue;
            }

            offer.setStatus("EXPIRED");
            riderOfferRepository.save(offer);

            // Try the next nearest rider
            if (order.getStatus() == OrderStatus.READY
                    && order.getRider() == null) {

                offerNextRider(order);
            }
        }
    }
}
