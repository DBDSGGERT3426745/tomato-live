
package com.tomato_live.tomato_live.service;

import com.tomato_live.tomato_live.entity.Restaurant;
import com.tomato_live.tomato_live.entity.Rider;
import com.tomato_live.tomato_live.repository.RestaurantRepository;
import com.tomato_live.tomato_live.repository.RiderRepository;
import org.springframework.stereotype.Service;

import java.util.Comparator;
import java.util.List;

@Service
public class RiderService {

    private final RestaurantRepository restaurantRepository;
    private final RiderRepository riderRepository;

    public RiderService(
            RiderRepository riderRepository,
            RestaurantRepository restaurantRepository) {
        this.riderRepository = riderRepository;
        this.restaurantRepository = restaurantRepository;
    }

    public Rider createRider(Rider rider) {

        if (rider.getAccount() == null ||
                rider.getAccount().getId() == null) {
            throw new RuntimeException("Rider account is required");
        }

        Long accountId = rider.getAccount().getId();

        if (riderRepository.findByAccountId(accountId).isPresent()) {
            throw new RuntimeException(
                    "A rider profile already exists for this account"
            );
        }

        return riderRepository.save(rider);
    }

    public List<Rider> getAllRiders() {
        return riderRepository.findAll();
    }

    public List<Rider> getAvailableRiders() {
        return riderRepository.findByAvailableTrue();
    }

    public Rider updateRiderLocation(Long id, Double latitude, Double longitude) {
        Rider rider = riderRepository.findById(id)
                .orElseThrow(() -> new RuntimeException("Rider not found"));

        rider.setLatitude(latitude);
        rider.setLongitude(longitude);

        return riderRepository.save(rider);
    }

    public Rider updateRiderAvailability(Long id, boolean available) {
        Rider rider = riderRepository.findById(id)
                .orElseThrow(() -> new RuntimeException("Rider not found"));

        rider.setAvailable(available);

        return riderRepository.save(rider);
    }

    public Rider findNearestRider(Double latitude, Double longitude) {
        List<Rider> riders = riderRepository.findByAvailableTrue();

        Rider nearestRider = null;
        double minDistance = Double.MAX_VALUE;

        for (Rider rider : riders) {
            if (rider.getLatitude() == null || rider.getLongitude() == null) {
                continue;
            }

            double distance = calculateDistance(
                    latitude, longitude,
                    rider.getLatitude(), rider.getLongitude()
            );

            if (distance < minDistance) {
                minDistance = distance;
                nearestRider = rider;
            }
        }

        return nearestRider;
    }

    // Finds nearest rider and locks the selected database row.
    public Rider findNearestAvailableRiderForUpdate(
            Double latitude, Double longitude) {

        List<Rider> riders = riderRepository.findByAvailableTrue();

        riders.removeIf(rider ->
                rider.getLatitude() == null ||
                        rider.getLongitude() == null
        );

        riders.sort(Comparator.comparingDouble(rider ->
                calculateDistance(
                        latitude,
                        longitude,
                        rider.getLatitude(),
                        rider.getLongitude()
                )
        ));

        for (Rider candidate : riders) {
            Rider lockedRider =
                    riderRepository.findAvailableRiderByIdForUpdate(
                            candidate.getId()
                    );

            if (lockedRider != null) {
                return lockedRider;
            }
        }

        return null;
    }

    private double calculateDistance(
            double lat1, double lon1,
            double lat2, double lon2) {

        final int R = 6371;

        double latDistance = Math.toRadians(lat2 - lat1);
        double lonDistance = Math.toRadians(lon2 - lon1);

        double a = Math.sin(latDistance / 2) * Math.sin(latDistance / 2)
                + Math.cos(Math.toRadians(lat1))
                * Math.cos(Math.toRadians(lat2))
                * Math.sin(lonDistance / 2)
                * Math.sin(lonDistance / 2);
        a = Math.max(0.0, Math.min(1.0, a));

        double c = 2 * Math.atan2(
                Math.sqrt(a),
                Math.sqrt(1 - a)
        );

        return R * c;
    }

    public Rider findNearestRiderToRestaurant(Long restaurantId) {
        Restaurant restaurant = restaurantRepository.findById(restaurantId)
                .orElseThrow(() -> new RuntimeException("Restaurant not found"));

        return findNearestRider(
                restaurant.getLatitude(),
                restaurant.getLongitude()
        );
    }

    public Rider findNearestAvailableRiderToRestaurantForUpdate(
            Long restaurantId) {

        Restaurant restaurant = restaurantRepository.findById(restaurantId)
                .orElseThrow(() -> new RuntimeException("Restaurant not found"));

        return findNearestAvailableRiderForUpdate(
                restaurant.getLatitude(),
                restaurant.getLongitude()
        );
    }
}
