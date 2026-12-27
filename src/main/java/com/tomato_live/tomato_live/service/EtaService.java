package com.tomato_live.tomato_live.service;

import tools.jackson.databind.JsonNode;
import com.tomato_live.tomato_live.Dto.EtaResponse;
import com.tomato_live.tomato_live.entity.Order;
import com.tomato_live.tomato_live.entity.OrderStatus;
import com.tomato_live.tomato_live.entity.Restaurant;
import com.tomato_live.tomato_live.entity.Rider;

import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;

import java.time.Duration;
import java.time.LocalDateTime;

@Service
public class EtaService {

    private final RestClient restClient = RestClient.create();

    public EtaResponse refreshEta(Order order) {

        int preparationMinutes = calculateRemainingPreparation(order);
        int deliveryMinutes = 0;

        if (order.getStatus() != OrderStatus.DELIVERED &&
                order.getStatus() != OrderStatus.CANCELLED) {

            Double startLatitude;
            Double startLongitude;

            if (order.getStatus() == OrderStatus.PICKED_UP) {

                Rider rider = order.getRider();

                if (rider == null ||
                        rider.getLatitude() == null ||
                        rider.getLongitude() == null) {
                    throw new IllegalStateException(
                            "Rider location is not available"
                    );
                }

                startLatitude = rider.getLatitude();
                startLongitude = rider.getLongitude();

            } else {

                Restaurant restaurant = order.getRestaurant();

                if (restaurant == null ||
                        restaurant.getLatitude() == null ||
                        restaurant.getLongitude() == null) {
                    throw new IllegalStateException(
                            "Restaurant location is not available"
                    );
                }

                startLatitude = restaurant.getLatitude();
                startLongitude = restaurant.getLongitude();
            }

            deliveryMinutes = calculateTravelMinutes(
                    startLatitude,
                    startLongitude,
                    order.getDeliveryLatitude(),
                    order.getDeliveryLongitude()
            );
        }

        int totalEta = preparationMinutes + deliveryMinutes;

        order.setEtaMinutes(totalEta);

        return new EtaResponse(
                order.getId(),
                order.getStatus().name(),
                preparationMinutes,
                deliveryMinutes,
                totalEta
        );
    }

    private int calculateRemainingPreparation(Order order) {

        if (order.getStatus() == OrderStatus.READY ||
                order.getStatus() == OrderStatus.PICKED_UP ||
                order.getStatus() == OrderStatus.DELIVERED ||
                order.getStatus() == OrderStatus.CANCELLED) {
            return 0;
        }

        int preparationTime = order.getPreparationTimeMinutes() == null
                ? 20
                : order.getPreparationTimeMinutes();

        if (order.getStatus() == OrderStatus.PLACED) {
            return preparationTime;
        }

        if (order.getStatus() == OrderStatus.ACCEPTED &&
                order.getAcceptedAt() != null) {

            long elapsed = Duration.between(
                    order.getAcceptedAt(),
                    LocalDateTime.now()
            ).toMinutes();

            return (int) Math.max(0, preparationTime - elapsed);
        }

        return preparationTime;
    }

    private int calculateTravelMinutes(
            double startLatitude,
            double startLongitude,
            Double endLatitude,
            Double endLongitude) {

        if (endLatitude == null || endLongitude == null) {
            throw new IllegalStateException(
                    "Customer delivery coordinates are required"
            );
        }

        try {
            String url =
                    "https://router.project-osrm.org/route/v1/driving/"
                            + startLongitude + "," + startLatitude
                            + ";"
                            + endLongitude + "," + endLatitude
                            + "?overview=false";

            JsonNode response = restClient.get()
                    .uri(url)
                    .retrieve()
                    .body(JsonNode.class);

            if (response != null &&
                    "Ok".equals(response.path("code").asText()) &&
                    response.path("routes").isArray() &&
                    !response.path("routes").isEmpty()) {

                double durationSeconds = response
                        .path("routes")
                        .get(0)
                        .path("duration")
                        .asDouble();

                return (int) Math.ceil(durationSeconds / 60.0);
            }

        } catch (Exception exception) {
            // Use approximate fallback if routing service is unavailable.
        }

        return calculateFallbackMinutes(
                startLatitude,
                startLongitude,
                endLatitude,
                endLongitude
        );
    }

    private int calculateFallbackMinutes(
            double lat1,
            double lon1,
            double lat2,
            double lon2) {

        double earthRadius = 6371.0;

        double dLat = Math.toRadians(lat2 - lat1);
        double dLon = Math.toRadians(lon2 - lon1);

        double a = Math.sin(dLat / 2) * Math.sin(dLat / 2)
                + Math.cos(Math.toRadians(lat1))
                * Math.cos(Math.toRadians(lat2))
                * Math.sin(dLon / 2) * Math.sin(dLon / 2);

        a = Math.max(0, Math.min(1, a));

        double distance = earthRadius * 2
                * Math.atan2(Math.sqrt(a), Math.sqrt(1 - a));

        // Approximate road distance = straight distance * 1.3
        // Assumed average speed = 20 km/hour.
        return (int) Math.ceil((distance * 1.3 / 20.0) * 60);
    }
}
