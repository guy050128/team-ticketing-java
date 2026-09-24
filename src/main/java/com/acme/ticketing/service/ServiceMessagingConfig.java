package com.acme.ticketing.service;

import java.util.List;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpStatus;
import org.springframework.messaging.Message;
import org.springframework.messaging.MessageChannel;
import org.springframework.messaging.simp.config.ChannelRegistration;
import org.springframework.messaging.simp.config.MessageBrokerRegistry;
import org.springframework.messaging.simp.stomp.StompCommand;
import org.springframework.messaging.simp.stomp.StompHeaderAccessor;
import org.springframework.messaging.support.ChannelInterceptor;
import org.springframework.messaging.support.MessageHeaderAccessor;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.socket.config.annotation.EnableWebSocketMessageBroker;
import org.springframework.web.socket.config.annotation.StompEndpointRegistry;
import org.springframework.web.socket.config.annotation.WebSocketMessageBrokerConfigurer;

@Configuration
@EnableWebSocketMessageBroker
public class ServiceMessagingConfig implements WebSocketMessageBrokerConfigurer {
    private final JwtDecoder decoder;
    private final List<String> allowedOrigins;

    public ServiceMessagingConfig(JwtDecoder decoder,
                                  @Value("${app.websocket.allowed-origins:*}") List<String> allowedOrigins) {
        this.decoder = decoder; this.allowedOrigins = allowedOrigins;
    }

    @Override public void registerStompEndpoints(StompEndpointRegistry registry) {
        registry.addEndpoint("/ws").setAllowedOriginPatterns(allowedOrigins.toArray(String[]::new));
    }
    @Override public void configureMessageBroker(MessageBrokerRegistry registry) {
        registry.enableSimpleBroker("/queue"); registry.setUserDestinationPrefix("/user"); registry.setApplicationDestinationPrefixes("/app");
    }
    @Override public void configureClientInboundChannel(ChannelRegistration registration) {
        registration.interceptors(new ChannelInterceptor() {
            @Override public Message<?> preSend(Message<?> message, MessageChannel channel) {
                StompHeaderAccessor accessor = MessageHeaderAccessor.getAccessor(message, StompHeaderAccessor.class);
                if (accessor == null) return message;
                if (StompCommand.CONNECT.equals(accessor.getCommand())) {
                    String authorization = accessor.getFirstNativeHeader("Authorization");
                    if (authorization == null || !authorization.startsWith("Bearer ")) throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "websocket_token_required");
                    var jwt = decoder.decode(authorization.substring(7));
                    accessor.setUser(new UsernamePasswordAuthenticationToken(jwt.getSubject(), null, List.of()));
                } else if (accessor.getUser() == null) {
                    throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "websocket_authentication_required");
                }
                String destination = accessor.getDestination();
                if (StompCommand.SUBSCRIBE.equals(accessor.getCommand()) && (destination == null || !destination.startsWith("/user/queue/")))
                    throw new ResponseStatusException(HttpStatus.FORBIDDEN, "websocket_subscription_forbidden");
                if (StompCommand.SEND.equals(accessor.getCommand()))
                    throw new ResponseStatusException(HttpStatus.FORBIDDEN, "websocket_send_not_supported_use_rest");
                return message;
            }
        });
    }
}
