
package com.tomato_live.tomato_live.config;

import com.tomato_live.tomato_live.entity.UserRole;
import com.tomato_live.tomato_live.service.JwtService;

import io.jsonwebtoken.JwtException;

import org.springframework.context.annotation.Configuration;
import org.springframework.messaging.Message;
import org.springframework.messaging.MessageChannel;
import org.springframework.messaging.simp.config.ChannelRegistration;
import org.springframework.messaging.simp.config.MessageBrokerRegistry;
import org.springframework.messaging.simp.stomp.StompCommand;
import org.springframework.messaging.simp.stomp.StompHeaderAccessor;
import org.springframework.messaging.support.ChannelInterceptor;
import org.springframework.messaging.support.MessageHeaderAccessor;

import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;

import org.springframework.web.socket.config.annotation.EnableWebSocketMessageBroker;
import org.springframework.web.socket.config.annotation.StompEndpointRegistry;
import org.springframework.web.socket.config.annotation.WebSocketMessageBrokerConfigurer;

import java.util.List;

@Configuration
@EnableWebSocketMessageBroker
public class WebSocketConfig implements WebSocketMessageBrokerConfigurer {

    private final JwtService jwtService;

    public WebSocketConfig(JwtService jwtService) {
        this.jwtService = jwtService;
    }

    @Override
    public void configureMessageBroker(MessageBrokerRegistry config) {
        config.enableSimpleBroker("/topic");
        config.setApplicationDestinationPrefixes("/app");
    }

    @Override
    public void registerStompEndpoints(StompEndpointRegistry registry) {
        registry.addEndpoint("/ws")
                .setAllowedOriginPatterns("*");
    }

    @Override
    public void configureClientInboundChannel(ChannelRegistration registration) {

        registration.interceptors(new ChannelInterceptor() {

            @Override
            public Message<?> preSend(
                    Message<?> message,
                    MessageChannel channel) {

                StompHeaderAccessor accessor =
                        MessageHeaderAccessor.getAccessor(
                                message,
                                StompHeaderAccessor.class
                        );

                if (accessor != null &&
                        StompCommand.CONNECT.equals(accessor.getCommand())) {

                    String authHeader =
                            accessor.getFirstNativeHeader("Authorization");

                    if (authHeader == null ||
                            !authHeader.startsWith("Bearer ")) {
                        throw new SecurityException(
                                "Missing WebSocket JWT token"
                        );
                    }

                    String token = authHeader.substring(7);

                    try {
                        String email = jwtService.extractEmail(token);

                        if (!jwtService.isTokenValid(token, email)) {
                            throw new SecurityException("Invalid JWT token");
                        }

                        UserRole role = jwtService.extractRole(token);

                        UsernamePasswordAuthenticationToken authentication =
                                new UsernamePasswordAuthenticationToken(
                                        email,
                                        null,
                                        List.of(
                                                new SimpleGrantedAuthority(
                                                        "ROLE_" + role.name()
                                                )
                                        )
                                );

                        accessor.setUser(authentication);

                    } catch (JwtException | IllegalArgumentException ex) {
                        throw new SecurityException(
                                "Invalid WebSocket JWT token",
                                ex
                        );
                    }
                }

                return message;
            }
        });
    }
}
