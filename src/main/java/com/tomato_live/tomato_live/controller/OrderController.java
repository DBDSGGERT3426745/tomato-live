
package com.tomato_live.tomato_live.controller;

import com.tomato_live.tomato_live.entity.*;
import com.tomato_live.tomato_live.repository.*;
import com.tomato_live.tomato_live.service.OrderService;
import com.tomato_live.tomato_live.service.EtaService;
import com.tomato_live.tomato_live.Dto.EtaResponse;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import java.security.Principal;
import java.util.List;

@RestController
@RequestMapping("/api/orders")
public class OrderController {

    private final OrderService orderService;
    private final OrderRepository orderRepository;
    private final CustomerRepository customerRepository;
    private final RestaurantRepository restaurantRepository;
    private final EtaService etaService;

    public OrderController(
            OrderService orderService,
            OrderRepository orderRepository,
            CustomerRepository customerRepository,
            RestaurantRepository restaurantRepository,
            EtaService etaService) {

        this.orderService = orderService;
        this.orderRepository = orderRepository;
        this.customerRepository = customerRepository;
        this.restaurantRepository = restaurantRepository;
        this.etaService = etaService;
    }

    @GetMapping
    public Page<Order> getAllOrders(Pageable pageable) {
        return orderService.getAllOrders(pageable);
    }

    @GetMapping("/{id}")
    public Order getOrderById(
            @PathVariable Long id,
            @AuthenticationPrincipal String email) {

        Customer user = getUser(email);

        Order order = orderRepository.findWithItemsById(id)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND, "Order not found"));

        boolean isCustomerOwner =
                user.getRole() == UserRole.CUSTOMER
                        && order.getCustomerId().equals(user.getId());

        boolean isRestaurantOwner =
                user.getRole() == UserRole.RESTAURANT_OWNER
                        && order.getRestaurant() != null
                        && order.getRestaurant().getOwner() != null
                        && order.getRestaurant().getOwner()
                        .getId().equals(user.getId());

        boolean isAssignedRider =
                user.getRole() == UserRole.RIDER
                        && order.getRider() != null
                        && order.getRider().getAccount() != null
                        && order.getRider().getAccount()
                        .getId().equals(user.getId());

        boolean isAdmin = user.getRole() == UserRole.ADMIN;

        if (!isCustomerOwner && !isRestaurantOwner
                && !isAssignedRider && !isAdmin) {
            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN, "Access denied");
        }

        return order;
    }

    @PostMapping
    public Order createOrder(
            @RequestBody Order order,
            @RequestHeader("Idempotency-Key") String idempotencyKey,
            @AuthenticationPrincipal String email) {

        Customer customer = getUser(email);

        if (customer.getRole() != UserRole.CUSTOMER) {
            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN,
                    "Only customers can place orders"
            );
        }

        order.setCustomerId(customer.getId());

        return orderService.createOrderWithIdempotency(
                order,
                idempotencyKey
        );
    }

    @GetMapping("/{id}/eta")
    public EtaResponse getOrderEta(
            @PathVariable Long id,
            @AuthenticationPrincipal String email) {

        Customer customer = getUser(email);

        Order order = orderRepository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Order not found"
                ));

        if (customer.getRole() != UserRole.CUSTOMER
                || !order.getCustomerId().equals(customer.getId())) {

            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN,
                    "Access denied"
            );
        }

        EtaResponse response = etaService.refreshEta(order);

        orderRepository.save(order);

        return response;
    }

    @RequestMapping(
            value = "/{id}/status",
            method = {RequestMethod.PUT, RequestMethod.POST}
    )
    public Order updateOrderStatus(
            @PathVariable Long id,
            @RequestParam OrderStatus status,
            Principal principal) {

        Customer user = getUser(principal.getName());

        Order order = orderRepository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Order not found"
                ));

        // ADMIN
        if (user.getRole() == UserRole.ADMIN) {

            if (status == OrderStatus.ACCEPTED
                    && order.getRider() == null) {
                return orderService.acceptOrderAndAssignRider(id);
            }

            orderService.updateOrderStatus(id, status);

            return orderRepository.findWithItemsById(id)
                    .orElseThrow(() -> new ResponseStatusException(
                            HttpStatus.NOT_FOUND,
                            "Order not found"
                    ));
        }

        // RESTAURANT OWNER
        if (user.getRole() == UserRole.RESTAURANT_OWNER) {

            verifyRestaurantOwner(
                    order.getRestaurant().getId(),
                    principal.getName()
            );

            if (status != OrderStatus.ACCEPTED
                    && status != OrderStatus.READY) {

                throw new ResponseStatusException(
                        HttpStatus.FORBIDDEN,
                        "Restaurant owner can only accept or mark order as ready"
                );
            }

            if (status == OrderStatus.ACCEPTED) {
                return orderService.acceptOrderAndAssignRider(id);
            }

            return orderService.updateOrderStatus(id, status);
        }

        // RIDER
        if (user.getRole() == UserRole.RIDER) {

            if (order.getRider() == null
                    || order.getRider().getAccount() == null
                    || !order.getRider().getAccount()
                    .getId().equals(user.getId())) {

                throw new ResponseStatusException(
                        HttpStatus.FORBIDDEN,
                        "You are not assigned to this order"
                );
            }

            if (status != OrderStatus.PICKED_UP
                    && status != OrderStatus.DELIVERED) {

                throw new ResponseStatusException(
                        HttpStatus.FORBIDDEN,
                        "Rider can only pick up or deliver an order"
                );
            }

            return orderService.updateOrderStatus(id, status);
        }

        throw new ResponseStatusException(
                HttpStatus.FORBIDDEN,
                "Access denied"
        );
    }

    @GetMapping("/rider/me")
    public Page<Order> getRiderOrders(
            Pageable pageable,
            @AuthenticationPrincipal String email) {

        Customer rider = getUser(email);

        if (rider.getRole() != UserRole.RIDER) {
            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN,
                    "Only riders can access their assigned orders"
            );
        }

        return orderService.getRiderOrdersPaginated(
                rider.getId(),
                pageable
        );
    }

    @GetMapping("/customer/{customerId}")
    public List<Order> getOrdersByCustomer(
            @PathVariable Long customerId,
            @AuthenticationPrincipal String email) {

        Customer customer = getUser(email);
        verifyCustomerAccess(customer, customerId);

        return orderService.getOrdersByCustomer(customerId);
    }

    @GetMapping("/customer/{customerId}/paginated")
    public Page<Order> getCustomerOrdersPaginated(
            @PathVariable Long customerId,
            Pageable pageable,
            @AuthenticationPrincipal String email) {

        Customer customer = getUser(email);
        verifyCustomerAccess(customer, customerId);

        return orderService.getCustomerOrdersPaginated(
                customerId,
                pageable
        );
    }

    @GetMapping("/restaurant/{restaurantId}")
    public List<Order> getOrdersByRestaurant(
            @PathVariable Long restaurantId,
            @AuthenticationPrincipal String email) {

        verifyRestaurantOwner(restaurantId, email);

        return orderService.getOrdersByRestaurant(restaurantId);
    }

    @GetMapping("/restaurant/{restaurantId}/paginated")
    public Page<Order> getRestaurantOrdersPaginated(
            @PathVariable Long restaurantId,
            Pageable pageable,
            @AuthenticationPrincipal String email) {

        verifyRestaurantOwner(restaurantId, email);

        return orderService.getRestaurantOrdersPaginated(
                restaurantId,
                pageable
        );
    }

    @PutMapping("/{id}/cancel")
    public Order cancelOrder(
            @PathVariable Long id,
            @AuthenticationPrincipal String email) {

        Customer customer = getUser(email);

        Order order = orderRepository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Order not found"
                ));

        if (customer.getRole() != UserRole.CUSTOMER
                || !order.getCustomerId().equals(customer.getId())) {

            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN,
                    "Access denied"
            );
        }

        return orderService.cancelOrder(id);
    }

    @GetMapping("/{id}/status")
    public OrderStatus getOrderStatus(
            @PathVariable Long id,
            @AuthenticationPrincipal String email) {

        Customer customer = getUser(email);

        Order order = orderRepository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Order not found"
                ));

        if (customer.getRole() != UserRole.CUSTOMER
                || !order.getCustomerId().equals(customer.getId())) {

            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN,
                    "Access denied"
            );
        }

        return orderService.getOrderStatus(id);
    }

    // HELPER METHODS

    private Customer getUser(String email) {
        return customerRepository.findByEmail(email)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.UNAUTHORIZED,
                        "User not found"
                ));
    }

    private void verifyCustomerAccess(
            Customer customer,
            Long customerId) {

        if (customer.getRole() != UserRole.CUSTOMER
                || !customer.getId().equals(customerId)) {

            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN,
                    "Access denied"
            );
        }
    }

    private void verifyRestaurantOwner(
            Long restaurantId,
            String email) {

        Customer user = getUser(email);

        if (user.getRole() == UserRole.ADMIN) {
            return;
        }

        if (user.getRole() != UserRole.RESTAURANT_OWNER) {
            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN
            );
        }

        Restaurant restaurant = restaurantRepository.findById(restaurantId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Restaurant not found"
                ));

        if (restaurant.getOwner() == null
                || !restaurant.getOwner().getId().equals(user.getId())) {

            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN,
                    "You cannot access another restaurant's orders"
            );
        }
    }
}
