
package com.tomato_live.tomato_live.controller;

import com.tomato_live.tomato_live.Dto.AiChatRequest;
import com.tomato_live.tomato_live.Dto.EtaResponse;
import com.tomato_live.tomato_live.entity.*;
import com.tomato_live.tomato_live.repository.*;
import com.tomato_live.tomato_live.service.AiCustomerHelpService;
import com.tomato_live.tomato_live.service.EtaService;

import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.http.HttpStatus;

@RestController
@RequestMapping("/api/ai")
public class AiCustomerHelpController {

    private final AiCustomerHelpService aiCustomerHelpService;
    private final CustomerRepository customerRepository;
    private final RestaurantRepository restaurantRepository;
    private final FoodItemRepository foodItemRepository;
    private final OrderRepository orderRepository;
    private final EtaService etaService;

    public AiCustomerHelpController(
            AiCustomerHelpService aiCustomerHelpService,
            CustomerRepository customerRepository,
            RestaurantRepository restaurantRepository,
            FoodItemRepository foodItemRepository,
            OrderRepository orderRepository,
            EtaService etaService) {

        this.aiCustomerHelpService = aiCustomerHelpService;
        this.customerRepository = customerRepository;
        this.restaurantRepository = restaurantRepository;
        this.foodItemRepository = foodItemRepository;
        this.orderRepository = orderRepository;
        this.etaService = etaService;
    }

    @PostMapping("/customer-help")
    public String customerHelp(
            @RequestBody AiChatRequest request,
            @AuthenticationPrincipal String email) {

        Customer customer = customerRepository.findByEmail(email)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.UNAUTHORIZED,
                        "User not found"
                ));

        if (customer.getRole() != UserRole.CUSTOMER) {
            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN,
                    "Only customers can use AI customer help"
            );
        }

        if (request.getQuestion() == null ||
                request.getQuestion().isBlank()) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Question is required"
            );
        }

        if (request.getQuestion().length() > 2000) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Question must not exceed 2000 characters"
            );
        }

        String restaurantContext = "No restaurant selected.";

        if (request.getRestaurantId() != null) {

            Restaurant restaurant = restaurantRepository
                    .findById(request.getRestaurantId())
                    .orElseThrow(() -> new ResponseStatusException(
                            HttpStatus.NOT_FOUND,
                            "Restaurant not found"
                    ));

            var foodItems = foodItemRepository.findByRestaurantId(
                    restaurant.getId()
            );

            StringBuilder menu = new StringBuilder();

            menu.append("Restaurant: ")
                    .append(restaurant.getName())
                    .append("\nAddress: ")
                    .append(restaurant.getAddress())
                    .append("\nMenu:\n");

            for (var foodItem : foodItems) {
                menu.append(foodItem.getName())
                        .append(" | Price: ")
                        .append(foodItem.getPrice())
                        .append(" | Available: ")
                        .append(foodItem.isAvailable())
                        .append("\n");
            }

            restaurantContext = menu.toString();
        }

        String orderContext = "No order selected.";

        if (request.getOrderId() != null) {

            Order order = orderRepository.findById(request.getOrderId())
                    .orElseThrow(() -> new ResponseStatusException(
                            HttpStatus.NOT_FOUND,
                            "Order not found"
                    ));

            if (!order.getCustomerId().equals(customer.getId())) {
                throw new ResponseStatusException(
                        HttpStatus.FORBIDDEN,
                        "You cannot access another customer's order"
                );
            }

            EtaResponse etaResponse = etaService.refreshEta(order);

            orderContext = "Order ID: " + order.getId()
                    + "\nOrder Status: " + order.getStatus()
                    + "\nOrder Total: " + order.getTotal()
                    + "\nPreparation Time Remaining: "
                    + etaResponse.preparationMinutesRemaining()
                    + " minutes"
                    + "\nDelivery Time: "
                    + etaResponse.deliveryMinutes()
                    + " minutes"
                    + "\nTotal Estimated Arrival Time: "
                    + etaResponse.totalEtaMinutes()
                    + " minutes";
        }

        return aiCustomerHelpService.getCustomerHelp(
                request.getQuestion(),
                restaurantContext,
                orderContext
        );
    }
}
