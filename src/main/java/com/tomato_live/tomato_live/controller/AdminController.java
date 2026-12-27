package com.tomato_live.tomato_live.controller;

import com.tomato_live.tomato_live.entity.Customer;
import com.tomato_live.tomato_live.entity.UserRole;
import com.tomato_live.tomato_live.service.CustomerService;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping("/api/admin")
public class AdminController {

    private final CustomerService customerService;

    public AdminController(CustomerService customerService) {
        this.customerService = customerService;
    }

    @PatchMapping("/customers/{id}/role")
    public Map<String, Object> updateCustomerRole(
            @PathVariable Long id,
            @RequestParam UserRole role) {

        Customer customer =
                customerService.updateCustomerRole(id, role);

        return Map.of(
                "message", "Customer role updated successfully",
                "customerId", customer.getId(),
                "name", customer.getName(),
                "email", customer.getEmail(),
                "role", customer.getRole()
        );
    }
}