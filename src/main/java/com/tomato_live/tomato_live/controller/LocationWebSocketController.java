package com.tomato_live.tomato_live.controller;

import com.tomato_live.tomato_live.Dto.LocationMessage;
import com.tomato_live.tomato_live.Dto.EtaResponse;
import com.tomato_live.tomato_live.entity.Order;
import com.tomato_live.tomato_live.entity.Rider;
import com.tomato_live.tomato_live.repository.OrderRepository;
import com.tomato_live.tomato_live.service.EtaService;
import com.tomato_live.tomato_live.service.RiderService;

import org.springframework.messaging.handler.annotation.MessageMapping;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.stereotype.Controller;

import java.security.Principal;

@Controller
public class LocationWebSocketController {

    private final SimpMessagingTemplate messagingTemplate;
    private final RiderService riderService;
    private final OrderRepository orderRepository;
    private final EtaService etaService;

    public LocationWebSocketController(
            SimpMessagingTemplate messagingTemplate,
            RiderService riderService,
            OrderRepository orderRepository,
            EtaService etaService) {

        this.messagingTemplate = messagingTemplate;
        this.riderService = riderService;
        this.orderRepository = orderRepository;
        this.etaService = etaService;
    }

    @MessageMapping("/location")
    public void updateLocation(
            LocationMessage message,
            Principal principal) {

        if (principal == null) {
            throw new SecurityException(
                    "Unauthenticated WebSocket user"
            );
        }

        if (message.getRiderId() == null ||
                message.getOrderId() == null ||
                message.getLatitude() == null ||
                message.getLongitude() == null) {
            throw new IllegalArgumentException(
                    "Rider ID, order ID and coordinates are required"
            );
        }

        if (message.getLatitude() < -90 ||
                message.getLatitude() > 90 ||
                message.getLongitude() < -180 ||
                message.getLongitude() > 180) {
            throw new IllegalArgumentException(
                    "Invalid latitude or longitude"
            );
        }

        Order order = orderRepository.findById(message.getOrderId())
                .orElseThrow(() ->
                        new IllegalArgumentException("Order not found"));

        Rider assignedRider = order.getRider();

        if (assignedRider == null ||
                !assignedRider.getId().equals(message.getRiderId())) {
            throw new SecurityException(
                    "Rider is not assigned to this order"
            );
        }

        if (assignedRider.getAccount() == null ||
                !assignedRider.getAccount().getEmail()
                        .equalsIgnoreCase(principal.getName())) {
            throw new SecurityException(
                    "You are not authorized to update this rider location"
            );
        }

        riderService.updateRiderLocation(
                assignedRider.getId(),
                message.getLatitude(),
                message.getLongitude()
        );

        messagingTemplate.convertAndSend(
                "/topic/orders/" + order.getId() + "/location",
                message
        );

        Order updatedOrder = orderRepository.findById(order.getId())
                .orElseThrow(() ->
                        new IllegalArgumentException("Order not found"));

        EtaResponse eta = etaService.refreshEta(updatedOrder);

        orderRepository.save(updatedOrder);

        messagingTemplate.convertAndSend(
                "/topic/orders/" + order.getId() + "/eta",
                eta
        );
    }
}