
package com.tomato_live.tomato_live.controller;

import com.tomato_live.tomato_live.entity.Customer;
import com.tomato_live.tomato_live.repository.CustomerRepository;
import com.tomato_live.tomato_live.service.CustomerService;

import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import java.util.HashMap;
import java.util.Map;

@RestController
@RequestMapping("/api/customers")
public class CustomerController {

    private final CustomerService customerService;
    private final CustomerRepository customerRepository;

    public CustomerController(
            CustomerService customerService,
            CustomerRepository customerRepository) {

        this.customerService = customerService;
        this.customerRepository = customerRepository;
    }

    @GetMapping("/me")
    public Map<String, Object> getMyProfile(
            @AuthenticationPrincipal String email) {

        Customer customer = getAuthenticatedCustomer(email);

        return customerResponse(customer);
    }

    @PutMapping("/me")
    public Map<String, Object> updateMyProfile(
            @AuthenticationPrincipal String email,
            @RequestBody Customer updatedCustomer) {

        Customer existingCustomer = getAuthenticatedCustomer(email);

        existingCustomer.setName(updatedCustomer.getName());
        existingCustomer.setPhone(updatedCustomer.getPhone());
        existingCustomer.setAddress(updatedCustomer.getAddress());

        Customer savedCustomer =
                customerService.updateCustomer(
                        existingCustomer.getId(),
                        existingCustomer
                );

        return customerResponse(savedCustomer);
    }

    @DeleteMapping("/me")
    public String deleteMyAccount(
            @AuthenticationPrincipal String email) {

        Customer customer = getAuthenticatedCustomer(email);

        customerService.deleteCustomer(customer.getId());

        return "Account deleted successfully";
    }

    private Customer getAuthenticatedCustomer(String email) {

        return customerRepository.findByEmail(email)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.UNAUTHORIZED,
                        "Customer not found"
                ));
    }

    private Map<String, Object> customerResponse(Customer customer) {

        Map<String, Object> response = new HashMap<>();

        response.put("id", customer.getId());
        response.put("name", customer.getName());
        response.put("email", customer.getEmail());
        response.put("phone", customer.getPhone());
        response.put("address", customer.getAddress());

        return response;
    }
}
