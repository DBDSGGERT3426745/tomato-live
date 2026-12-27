package com.tomato_live.tomato_live.controller;

import com.tomato_live.tomato_live.entity.Customer;
import com.tomato_live.tomato_live.entity.FoodItem;
import com.tomato_live.tomato_live.entity.Restaurant;
import com.tomato_live.tomato_live.entity.UserRole;
import com.tomato_live.tomato_live.repository.CustomerRepository;
import com.tomato_live.tomato_live.repository.FoodItemRepository;
import com.tomato_live.tomato_live.repository.RestaurantRepository;
import com.tomato_live.tomato_live.service.FoodItemService;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;

@RestController
@RequestMapping("/api/food-items")
public class FoodItemController {

    private final FoodItemService foodItemService;
    private final CustomerRepository customerRepository;
    private final RestaurantRepository restaurantRepository;
    private final FoodItemRepository foodItemRepository;

    public FoodItemController(
            FoodItemService foodItemService,
            CustomerRepository customerRepository,
            RestaurantRepository restaurantRepository,
            FoodItemRepository foodItemRepository) {

        this.foodItemService = foodItemService;
        this.customerRepository = customerRepository;
        this.restaurantRepository = restaurantRepository;
        this.foodItemRepository = foodItemRepository;
    }

    @PostMapping
    public FoodItem addFoodItem(
            @RequestBody FoodItem foodItem,
            @AuthenticationPrincipal String email) {

        Customer user = getUser(email);

        if (foodItem.getRestaurant() == null
                || foodItem.getRestaurant().getId() == null) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Restaurant ID is required"
            );
        }

        Long restaurantId = foodItem.getRestaurant().getId();

        Restaurant restaurant = restaurantRepository.findById(restaurantId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Restaurant not found"
                ));

        verifyRestaurantAccess(user, restaurant);

        foodItem.setRestaurant(restaurant);

        return foodItemService.addFoodItem(foodItem);
    }

    @GetMapping
    public List<FoodItem> getAllFoodItems() {
        return foodItemService.getAllFoodItems();
    }

    @GetMapping("/restaurant/{restaurantId}")
    public List<FoodItem> getFoodItemsByRestaurant(
            @PathVariable Long restaurantId) {

        return foodItemService.getFoodItemsByRestaurant(restaurantId);
    }

    @PatchMapping("/{id}/availability")
    public FoodItem updateFoodItemAvailability(
            @PathVariable Long id,
            @RequestParam boolean available,
            @AuthenticationPrincipal String email) {

        Customer user = getUser(email);

        FoodItem foodItem = getFoodItem(id);

        verifyRestaurantAccess(user, foodItem.getRestaurant());

        return foodItemService.updateFoodItemAvailability(id, available);
    }

    @DeleteMapping("/{id}")
    public String deleteFoodItem(
            @PathVariable Long id,
            @AuthenticationPrincipal String email) {

        Customer user = getUser(email);

        FoodItem foodItem = getFoodItem(id);

        verifyRestaurantAccess(user, foodItem.getRestaurant());

        foodItemService.deleteFoodItem(id);

        return "Food item deleted successfully";
    }

    private Customer getUser(String email) {
        return customerRepository.findByEmail(email)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.UNAUTHORIZED,
                        "User not found"
                ));
    }

    private FoodItem getFoodItem(Long id) {
        return foodItemRepository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Food item not found"
                ));
    }

    private void verifyRestaurantAccess(
            Customer user,
            Restaurant restaurant) {

        if (user.getRole() == UserRole.ADMIN) {
            return;
        }

        if (user.getRole() != UserRole.RESTAURANT_OWNER
                || restaurant.getOwner() == null
                || !restaurant.getOwner().getId().equals(user.getId())) {

            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN,
                    "You do not own this restaurant"
            );
        }
    }
}