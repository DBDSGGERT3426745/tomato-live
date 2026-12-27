package com.tomato_live.tomato_live.controller;

import com.tomato_live.tomato_live.entity.Customer;
import com.tomato_live.tomato_live.entity.Restaurant;
import com.tomato_live.tomato_live.entity.UserRole;
import com.tomato_live.tomato_live.repository.CustomerRepository;
import com.tomato_live.tomato_live.repository.RestaurantRepository;
import com.tomato_live.tomato_live.service.RestaurantService;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;

@RestController
@RequestMapping("/api/restaurants")
public class RestaurantController {

    private final RestaurantService restaurantService;
    private final CustomerRepository customerRepository;
    private final RestaurantRepository restaurantRepository;

    public RestaurantController(
            RestaurantService restaurantService,
            CustomerRepository customerRepository,
            RestaurantRepository restaurantRepository) {

        this.restaurantService = restaurantService;
        this.customerRepository = customerRepository;
        this.restaurantRepository = restaurantRepository;
    }

    @PostMapping
    public Restaurant createRestaurant(
            @RequestBody Restaurant restaurant,
            @AuthenticationPrincipal String email) {

        Customer user = getUser(email);

        if (user.getRole() == UserRole.RESTAURANT_OWNER) {
            restaurant.setOwner(user);
        } else if (user.getRole() == UserRole.ADMIN) {
            if (restaurant.getOwner() == null
                    || restaurant.getOwner().getId() == null) {
                throw new ResponseStatusException(
                        HttpStatus.BAD_REQUEST,
                        "Owner ID is required for admin-created restaurants"
                );
            }

            Customer owner = customerRepository.findById(
                    restaurant.getOwner().getId()
            ).orElseThrow(() -> new ResponseStatusException(
                    HttpStatus.NOT_FOUND, "Owner not found"));

            if (owner.getRole() != UserRole.RESTAURANT_OWNER) {
                throw new ResponseStatusException(
                        HttpStatus.BAD_REQUEST,
                        "Account is not a restaurant owner"
                );
            }

            restaurant.setOwner(owner);
        } else {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN);
        }

        return restaurantService.createRestaurant(restaurant);
    }

    @GetMapping
    public List<Restaurant> getAllRestaurants() {
        return restaurantService.getAllRestaurants();
    }

    @GetMapping("/{id}")
    public Restaurant getRestaurantById(@PathVariable Long id) {
        return restaurantService.getRestaurantById(id);
    }

    @PutMapping("/{id}")
    public Restaurant updateRestaurant(
            @PathVariable Long id,
            @RequestBody Restaurant updatedRestaurant,
            @AuthenticationPrincipal String email) {

        verifyRestaurantAccess(id, email);

        return restaurantService.updateRestaurant(id, updatedRestaurant);
    }

    @PatchMapping("/{id}/status")
    public Restaurant updateRestaurantStatus(
            @PathVariable Long id,
            @RequestParam boolean active,
            @AuthenticationPrincipal String email) {

        verifyRestaurantAccess(id, email);

        return restaurantService.updateRestaurantStatus(id, active);
    }

    private Customer getUser(String email) {
        return customerRepository.findByEmail(email)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.UNAUTHORIZED, "User not found"));
    }

    private void verifyRestaurantAccess(Long restaurantId, String email) {

        Customer user = getUser(email);

        if (user.getRole() == UserRole.ADMIN) {
            return;
        }

        Restaurant restaurant = restaurantRepository.findById(restaurantId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND, "Restaurant not found"));

        if (restaurant.getOwner() == null
                || !restaurant.getOwner().getId().equals(user.getId())) {

            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN,
                    "You do not own this restaurant"
            );
        }
    }
}