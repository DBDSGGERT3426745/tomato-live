
package com.tomato_live.tomato_live.service;

import com.tomato_live.tomato_live.entity.Order;
import com.tomato_live.tomato_live.entity.OrderStatus;
import com.tomato_live.tomato_live.entity.Restaurant;
import com.tomato_live.tomato_live.entity.Rider;
import com.tomato_live.tomato_live.exception.OrderNotFoundException;
import com.tomato_live.tomato_live.repository.FoodItemRepository;
import com.tomato_live.tomato_live.repository.OrderRepository;
import com.tomato_live.tomato_live.repository.RestaurantRepository;

import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;

@Service
public class OrderService {

    private final OrderRepository orderRepository;
    private final RiderService riderService;
    private final RestaurantRepository restaurantRepository;
    private final FoodItemRepository foodItemRepository;
    private final EtaService etaService;
    private final ApplicationEventPublisher eventPublisher;

    public OrderService(
            OrderRepository orderRepository,
            RiderService riderService,
            RestaurantRepository restaurantRepository,
            FoodItemRepository foodItemRepository,
            EtaService etaService,
            ApplicationEventPublisher eventPublisher) {

        this.orderRepository = orderRepository;
        this.riderService = riderService;
        this.restaurantRepository = restaurantRepository;
        this.foodItemRepository = foodItemRepository;
        this.etaService = etaService;
        this.eventPublisher = eventPublisher;
    }

    @Transactional
    public Order createOrder(Order order) {

        if (order.getCustomerId() == null) {
            throw new RuntimeException("Customer ID is required");
        }

        if (order.getRestaurant() == null ||
                order.getRestaurant().getId() == null) {
            throw new RuntimeException("Restaurant ID is required");
        }

        if (order.getItems() == null || order.getItems().isEmpty()) {
            throw new RuntimeException(
                    "Order must contain at least one food item");
        }

        if (order.getDeliveryAddress() == null ||
                order.getDeliveryAddress().isBlank()) {
            throw new RuntimeException("Delivery address is required");
        }

        if (order.getDeliveryLatitude() == null ||
                order.getDeliveryLongitude() == null ||
                order.getDeliveryLatitude() < -90 ||
                order.getDeliveryLatitude() > 90 ||
                order.getDeliveryLongitude() < -180 ||
                order.getDeliveryLongitude() > 180) {
            throw new RuntimeException(
                    "Valid delivery latitude and longitude are required");
        }

        Restaurant restaurant = restaurantRepository.findById(
                order.getRestaurant().getId()
        ).orElseThrow(() ->
                new RuntimeException("Restaurant not found"));

        if (restaurant.getLatitude() == null ||
                restaurant.getLongitude() == null) {
            throw new RuntimeException(
                    "Restaurant location is not configured");
        }

        double calculatedTotal = 0;

        for (var item : order.getItems()) {

            if (item.getFoodItem() == null ||
                    item.getFoodItem().getId() == null) {
                throw new RuntimeException("Food item ID is required");
            }

            if (item.getQuantity() == null ||
                    item.getQuantity() <= 0) {
                throw new RuntimeException("Invalid food item quantity");
            }

            var foodItem = foodItemRepository.findById(
                    item.getFoodItem().getId()
            ).orElseThrow(() ->
                    new RuntimeException("Food item not found"));

            if (!foodItem.isAvailable()) {
                throw new RuntimeException(
                        foodItem.getName() + " is currently unavailable");
            }

            if (foodItem.getRestaurant() == null ||
                    !foodItem.getRestaurant().getId()
                            .equals(restaurant.getId())) {
                throw new RuntimeException(
                        "Food item does not belong to this restaurant");
            }

            item.setFoodItem(foodItem);
            item.setOrder(order);
            item.setPrice(foodItem.getPrice());

            calculatedTotal += foodItem.getPrice() * item.getQuantity();
        }

        order.setRestaurant(restaurant);
        order.setTotal(calculatedTotal);

        if (order.getPreparationTimeMinutes() == null ||
                order.getPreparationTimeMinutes() <= 0) {
            order.setPreparationTimeMinutes(20);
        }

        Order savedOrder = orderRepository.save(order);

        etaService.refreshEta(savedOrder);

        return orderRepository.save(savedOrder);
    }

    @Transactional
    public Order createOrderWithIdempotency(
            Order order,
            String idempotencyKey) {

        if (idempotencyKey == null || idempotencyKey.isBlank()) {
            throw new RuntimeException(
                    "Idempotency-Key header is required");
        }

        if (idempotencyKey.length() > 200) {
            throw new RuntimeException(
                    "Idempotency-Key must not exceed 200 characters");
        }

        Order existingOrder = orderRepository
                .findByIdempotencyKey(idempotencyKey)
                .orElse(null);

        if (existingOrder != null) {

            if (order.getCustomerId() == null ||
                    !existingOrder.getCustomerId()
                            .equals(order.getCustomerId())) {
                throw new RuntimeException(
                        "Idempotency key already belongs to another customer");
            }

            return existingOrder;
        }

        order.setIdempotencyKey(idempotencyKey);

        return createOrder(order);
    }

    @Transactional
    public Order updateOrderStatus(Long id, OrderStatus newStatus) {

        Order order = orderRepository.findByIdForUpdate(id)
                .orElseThrow(() ->
                        new OrderNotFoundException("Order not found"));

        OrderStatus currentStatus = order.getStatus();

        boolean validTransition =
                (currentStatus == OrderStatus.PLACED &&
                        (newStatus == OrderStatus.ACCEPTED ||
                                newStatus == OrderStatus.CANCELLED))
                        || (currentStatus == OrderStatus.ACCEPTED &&
                        (newStatus == OrderStatus.READY ||
                                newStatus == OrderStatus.CANCELLED))
                        || (currentStatus == OrderStatus.READY &&
                        newStatus == OrderStatus.PICKED_UP)
                        || (currentStatus == OrderStatus.PICKED_UP &&
                        newStatus == OrderStatus.DELIVERED);

        if (!validTransition) {
            throw new RuntimeException(
                    "Invalid order status transition");
        }

        order.setStatus(newStatus);

        if (newStatus == OrderStatus.ACCEPTED) {
            order.setAcceptedAt(LocalDateTime.now());
        }

        if ((newStatus == OrderStatus.DELIVERED ||
                newStatus == OrderStatus.CANCELLED) &&
                order.getRider() != null) {

            riderService.updateRiderAvailability(
                    order.getRider().getId(),
                    true
            );
        }

        etaService.refreshEta(order);

        Order savedOrder = orderRepository.save(order);

        if (newStatus == OrderStatus.READY) {
            eventPublisher.publishEvent(
                    new DispatchRequestedEvent(savedOrder.getId())
            );
        }

        return savedOrder;
    }

    public List<Order> getOrdersByCustomer(Long customerId) {
        return orderRepository.findByCustomerId(customerId);
    }

    public List<Order> getOrdersByRestaurant(Long restaurantId) {
        return orderRepository.findByRestaurant_Id(restaurantId);
    }

    @Transactional
    public Order cancelOrder(Long id) {

        Order order = orderRepository.findByIdForUpdate(id)
                .orElseThrow(() ->
                        new OrderNotFoundException("Order not found"));

        if (order.getStatus() != OrderStatus.PLACED &&
                order.getStatus() != OrderStatus.ACCEPTED) {
            throw new RuntimeException("Order cannot be cancelled");
        }

        order.setStatus(OrderStatus.CANCELLED);

        if (order.getRider() != null) {
            riderService.updateRiderAvailability(
                    order.getRider().getId(),
                    true
            );
        }

        etaService.refreshEta(order);

        return orderRepository.save(order);
    }

    public OrderStatus getOrderStatus(Long id) {

        Order order = orderRepository.findById(id)
                .orElseThrow(() ->
                        new OrderNotFoundException("Order not found"));

        return order.getStatus();
    }

    public Page<Order> getAllOrders(Pageable pageable) {
        return orderRepository.findAll(pageable);
    }

    @Transactional
    public Order assignRiderToOrder(Long orderId) {

        Order order = orderRepository.findByIdForUpdate(orderId)
                .orElseThrow(() ->
                        new RuntimeException("Order not found"));

        if (order.getRider() != null) {
            throw new RuntimeException(
                    "Rider already assigned to this order");
        }

        Rider rider = riderService
                .findNearestAvailableRiderToRestaurantForUpdate(
                        order.getRestaurant().getId());

        if (rider == null) {
            throw new RuntimeException("No available rider found");
        }

        rider.setAvailable(false);
        order.setRider(rider);

        etaService.refreshEta(order);

        return orderRepository.save(order);
    }

    @Transactional
    public Order acceptOrderAndAssignRider(Long orderId) {

        Order order = orderRepository.findByIdForUpdate(orderId)
                .orElseThrow(() ->
                        new OrderNotFoundException("Order not found"));

        if (order.getStatus() != OrderStatus.PLACED) {
            throw new RuntimeException(
                    "Only PLACED orders can be accepted");
        }

        if (order.getRider() != null) {
            throw new RuntimeException(
                    "Rider already assigned to this order");
        }

        order.setStatus(OrderStatus.ACCEPTED);
        order.setAcceptedAt(LocalDateTime.now());

        Rider rider = riderService
                .findNearestAvailableRiderToRestaurantForUpdate(
                        order.getRestaurant().getId());

        if (rider == null) {
            throw new RuntimeException("No available rider found");
        }

        rider.setAvailable(false);
        order.setRider(rider);

        etaService.refreshEta(order);

        return orderRepository.save(order);
    }

    @Transactional
    public com.tomato_live.tomato_live.Dto.EtaResponse getUpdatedEta(
            Long orderId) {

        Order order = orderRepository.findById(orderId)
                .orElseThrow(() ->
                        new OrderNotFoundException("Order not found"));

        var response = etaService.refreshEta(order);

        orderRepository.save(order);

        return response;
    }

    public Page<Order> getCustomerOrdersPaginated(
            Long customerId,
            Pageable pageable) {
        return orderRepository.findByCustomerId(customerId, pageable);
    }

    public Page<Order> getRestaurantOrdersPaginated(
            Long restaurantId,
            Pageable pageable) {
        return orderRepository.findByRestaurant_Id(
                restaurantId, pageable);
    }

    public Page<Order> getRiderOrdersPaginated(
            Long accountId,
            Pageable pageable) {
        return orderRepository.findByRider_Account_Id(
                accountId, pageable);
    }
}
