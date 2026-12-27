
package com.tomato_live.tomato_live.service;

import com.tomato_live.tomato_live.entity.FoodItem;
import com.tomato_live.tomato_live.repository.FoodItemRepository;
import org.springframework.cache.annotation.CacheEvict;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
public class FoodItemService {

    private final FoodItemRepository foodItemRepository;

    public FoodItemService(FoodItemRepository foodItemRepository) {
        this.foodItemRepository = foodItemRepository;
    }

    @CacheEvict(value = {"foodItems", "restaurantFoodItems"}, allEntries = true)
    public FoodItem addFoodItem(FoodItem foodItem) {
        return foodItemRepository.save(foodItem);
    }

    @Cacheable(value = "foodItems")
    public List<FoodItem> getAllFoodItems() {
        return foodItemRepository.findAll();
    }

    @Cacheable(value = "restaurantFoodItems", key = "#restaurantId")
    public List<FoodItem> getFoodItemsByRestaurant(Long restaurantId) {
        return foodItemRepository.findByRestaurantId(restaurantId);
    }

    @CacheEvict(value = {"foodItems", "restaurantFoodItems"}, allEntries = true)
    public FoodItem updateFoodItem(Long id, FoodItem updatedFoodItem) {

        FoodItem foodItem = foodItemRepository.findById(id)
                .orElseThrow(() -> new RuntimeException("Food item not found"));

        foodItem.setName(updatedFoodItem.getName());
        foodItem.setDescription(updatedFoodItem.getDescription());
        foodItem.setPrice(updatedFoodItem.getPrice());
        foodItem.setAvailable(updatedFoodItem.isAvailable());

        return foodItemRepository.save(foodItem);
    }

    @CacheEvict(value = {"foodItems", "restaurantFoodItems"}, allEntries = true)
    public FoodItem updateFoodItemAvailability(Long id, boolean available) {

        FoodItem foodItem = foodItemRepository.findById(id)
                .orElseThrow(() -> new RuntimeException("Food item not found"));

        foodItem.setAvailable(available);

        return foodItemRepository.save(foodItem);
    }

    @CacheEvict(value = {"foodItems", "restaurantFoodItems"}, allEntries = true)
    public void deleteFoodItem(Long id) {

        FoodItem foodItem = foodItemRepository.findById(id)
                .orElseThrow(() -> new RuntimeException("Food item not found"));

        foodItemRepository.delete(foodItem);
    }
}
