package com.tomato_live.tomato_live.controller;

import com.tomato_live.tomato_live.Dto.LoginRequest;
import com.tomato_live.tomato_live.Dto.RegisterRequest;
import com.tomato_live.tomato_live.Dto.ChangePasswordRequest;
import com.tomato_live.tomato_live.entity.Customer;
import com.tomato_live.tomato_live.entity.UserRole;
import com.tomato_live.tomato_live.repository.CustomerRepository;
import com.tomato_live.tomato_live.service.CustomerService;
import com.tomato_live.tomato_live.service.JwtService;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import java.util.Map;

@RestController
@RequestMapping("/api/auth")
public class AuthController {

    private final CustomerService customerService;
    private final CustomerRepository customerRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;

    public AuthController(
            CustomerService customerService,
            CustomerRepository customerRepository,
            PasswordEncoder passwordEncoder,
            JwtService jwtService) {

        this.customerService = customerService;
        this.customerRepository = customerRepository;
        this.passwordEncoder = passwordEncoder;
        this.jwtService = jwtService;
    }

    @PostMapping("/register")
    public Map<String, Object> register(@RequestBody RegisterRequest request) {

        Customer customer = new Customer();

        customer.setName(request.getName());
        customer.setEmail(request.getEmail());
        customer.setPhone(request.getPhone());
        customer.setAddress(request.getAddress());
        customer.setPassword(request.getPassword());

        // Public registration always creates CUSTOMER.
        customer.setRole(UserRole.CUSTOMER);

        Customer savedCustomer = customerService.createCustomer(customer);

        String token = jwtService.generateToken(
                savedCustomer.getEmail(),
                savedCustomer.getRole()
        );

        return Map.of(
                "message", "Registration successful",
                "token", token,
                "customerId", savedCustomer.getId(),
                "name", savedCustomer.getName(),
                "email", savedCustomer.getEmail(),
                "role", savedCustomer.getRole()
        );
    }

    @PostMapping("/login")
    public Map<String, Object> login(@RequestBody LoginRequest request) {

        Customer customer = customerRepository.findByEmail(request.getEmail())
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.UNAUTHORIZED,
                        "Invalid email or password"
                ));

        if (!passwordEncoder.matches(
                request.getPassword(),
                customer.getPassword())) {

            throw new ResponseStatusException(
                    HttpStatus.UNAUTHORIZED,
                    "Invalid email or password"
            );
        }

        String token = jwtService.generateToken(
                customer.getEmail(),
                customer.getRole()
        );

        return Map.of(
                "message", "Login successful",
                "token", token,
                "customerId", customer.getId(),
                "name", customer.getName(),
                "email", customer.getEmail(),
                "role", customer.getRole()
        );
    }

    @PutMapping("/change-password")
    public Map<String, Object> changePassword(
            @AuthenticationPrincipal String email,
            @RequestBody ChangePasswordRequest request) {

        Customer customer = customerRepository.findByEmail(email)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.UNAUTHORIZED,
                        "Customer not found"
                ));

        if (!passwordEncoder.matches(
                request.getCurrentPassword(),
                customer.getPassword())) {

            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Current password is incorrect"
            );
        }

        if (request.getNewPassword() == null
                || request.getNewPassword().length() < 8) {

            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "New password must contain at least 8 characters"
            );
        }

        customer.setPassword(
                passwordEncoder.encode(request.getNewPassword())
        );

        customerRepository.save(customer);

        return Map.of("message", "Password changed successfully");
    }
}