
package com.tomato_live.tomato_live.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;

import java.util.List;

@Configuration
public class SecurityConfig {

    private final JwtAuthenticationFilter jwtAuthenticationFilter;

    public SecurityConfig(JwtAuthenticationFilter jwtAuthenticationFilter) {
        this.jwtAuthenticationFilter = jwtAuthenticationFilter;
    }

    @Bean
    public SecurityFilterChain securityFilterChain(HttpSecurity http)
            throws Exception {

        http
                .cors(cors -> cors.configurationSource(corsConfigurationSource()))
                .csrf(csrf -> csrf.disable())
                .httpBasic(basic -> basic.disable())
                .formLogin(form -> form.disable())

                .authorizeHttpRequests(auth -> auth

                        .requestMatchers(
                                "/", "/error", "/favicon.ico",
                                "/ws", "/ws/**"
                        ).permitAll()

                        .requestMatchers(
                                "/api/auth/register",
                                "/api/auth/login",
                                "/api/payments/webhook"
                        ).permitAll()

                        // Public GET endpoints
                        .requestMatchers(
                                HttpMethod.GET,
                                "/api/restaurants",
                                "/api/restaurants/**",
                                "/api/food-items",
                                "/api/food-items/**"
                        ).permitAll()

                        .requestMatchers(HttpMethod.OPTIONS, "/**").permitAll()

                        // Orders
                        .requestMatchers(HttpMethod.POST, "/api/orders")
                        .hasRole("CUSTOMER")

                        .requestMatchers(HttpMethod.GET, "/api/orders")
                        .hasRole("ADMIN")

                        .requestMatchers(HttpMethod.GET, "/api/orders/rider/me")
                        .hasRole("RIDER")

                        .requestMatchers("/api/orders/customer/**")
                        .hasRole("CUSTOMER")

                        .requestMatchers("/api/orders/restaurant/**")
                        .hasAnyRole("RESTAURANT_OWNER", "ADMIN")

                        .requestMatchers(HttpMethod.PUT, "/api/orders/*/cancel")
                        .hasRole("CUSTOMER")

                        .requestMatchers(HttpMethod.GET, "/api/orders/*/status")
                        .hasRole("CUSTOMER")

                        .requestMatchers(HttpMethod.PUT, "/api/orders/*/status")
                        .hasAnyRole("RESTAURANT_OWNER", "RIDER", "ADMIN")

                        // Restaurants
                        .requestMatchers(HttpMethod.POST, "/api/restaurants/**")
                        .hasAnyRole("RESTAURANT_OWNER", "ADMIN")

                        .requestMatchers(HttpMethod.PUT, "/api/restaurants/**")
                        .hasAnyRole("RESTAURANT_OWNER", "ADMIN")

                        .requestMatchers(HttpMethod.PATCH, "/api/restaurants/**")
                        .hasAnyRole("RESTAURANT_OWNER", "ADMIN")

                        // Riders
                        .requestMatchers(HttpMethod.POST, "/api/riders/**")
                        .hasRole("ADMIN")

                        .requestMatchers(HttpMethod.GET, "/api/riders/nearest/**")
                        .hasAnyRole("RESTAURANT_OWNER", "ADMIN")

                        .requestMatchers(HttpMethod.GET, "/api/riders/**")
                        .hasRole("ADMIN")

                        .requestMatchers(HttpMethod.PATCH, "/api/riders/**")
                        .hasAnyRole("RIDER", "ADMIN")

                        .requestMatchers("/api/admin/**")
                        .hasRole("ADMIN")

                        // All remaining API endpoints require authentication
                        .requestMatchers("/api/**").authenticated()

                        .anyRequest().permitAll()
                )

                .addFilterBefore(
                        jwtAuthenticationFilter,
                        UsernamePasswordAuthenticationFilter.class
                );

        return http.build();
    }

    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }

    @Bean
    public CorsConfigurationSource corsConfigurationSource() {

        CorsConfiguration config = new CorsConfiguration();

        config.setAllowedOrigins(List.of(
                "http://localhost:5173"
        ));

        config.setAllowedMethods(List.of(
                "GET", "POST", "PUT", "PATCH",
                "DELETE", "OPTIONS"
        ));

        config.setAllowedHeaders(List.of("*"));
        config.setAllowCredentials(true);

        UrlBasedCorsConfigurationSource source =
                new UrlBasedCorsConfigurationSource();

        source.registerCorsConfiguration("/**", config);

        return source;
    }
}
