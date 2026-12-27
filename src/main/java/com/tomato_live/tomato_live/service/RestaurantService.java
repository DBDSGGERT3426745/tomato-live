package com.tomato_live.tomato_live.service;

import com.tomato_live.tomato_live.entity.Restaurant;
import com.tomato_live.tomato_live.repository.RestaurantRepository;
import org.springframework.cache.annotation.CacheEvict;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
public class RestaurantService {

    private final RestaurantRepository restaurantRepository;

    public RestaurantService(RestaurantRepository restaurantRepository) {
        this.restaurantRepository = restaurantRepository;
    }

    @CacheEvict(value = {"restaurants", "restaurant"}, allEntries = true)
    public Restaurant createRestaurant(Restaurant restaurant) {
        return restaurantRepository.save(restaurant);
    }

    @Cacheable(value = "restaurants")
    public List<Restaurant> getAllRestaurants() {
        return restaurantRepository.findAll();
    }

    @Cacheable(value = "restaurant", key = "#id")
    public Restaurant getRestaurantById(Long id) {
        return restaurantRepository.findById(id)
                .orElseThrow(() -> new RuntimeException("Restaurant not found"));
    }

    @CacheEvict(value = {"restaurants", "restaurant"}, allEntries = true)
    public Restaurant updateRestaurant(Long id, Restaurant updatedRestaurant) {

        Restaurant restaurant = restaurantRepository.findById(id)
                .orElseThrow(() -> new RuntimeException("Restaurant not found"));

        restaurant.setName(updatedRestaurant.getName());
        restaurant.setAddress(updatedRestaurant.getAddress());
        restaurant.setPhone(updatedRestaurant.getPhone());
        restaurant.setActive(updatedRestaurant.isActive());

        if (updatedRestaurant.getLatitude() != null) {
            restaurant.setLatitude(updatedRestaurant.getLatitude());
        }

        if (updatedRestaurant.getLongitude() != null) {
            restaurant.setLongitude(updatedRestaurant.getLongitude());
        }

        return restaurantRepository.save(restaurant);
    }

    @CacheEvict(value = {"restaurants", "restaurant"}, allEntries = true)
    public Restaurant updateRestaurantStatus(Long id, boolean active) {

        Restaurant restaurant = restaurantRepository.findById(id)
                .orElseThrow(() -> new RuntimeException("Restaurant not found"));

        restaurant.setActive(active);

        return restaurantRepository.save(restaurant);
    }
}