package com.aram.legalaid.security;

import com.aram.legalaid.model.User;
import com.aram.legalaid.repository.UserRepository;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.HttpStatus;
import org.springframework.http.server.ServerHttpRequest;
import org.springframework.http.server.ServerHttpResponse;
import org.springframework.http.server.ServletServerHttpRequest;
import org.springframework.stereotype.Component;
import org.springframework.web.socket.WebSocketHandler;
import org.springframework.web.socket.server.HandshakeInterceptor;

import java.util.Map;

@Component
public class WebSocketHandshakeInterceptor implements HandshakeInterceptor {
    private final JwtUtil jwtUtil;
    private final UserRepository userRepository;
    private final WebSocketTicketService ticketService;

    public WebSocketHandshakeInterceptor(
            JwtUtil jwtUtil,
            UserRepository userRepository,
            WebSocketTicketService ticketService) {
        this.jwtUtil = jwtUtil;
        this.userRepository = userRepository;
        this.ticketService = ticketService;
    }

    @Override
    public boolean beforeHandshake(ServerHttpRequest request, ServerHttpResponse response,
                                   WebSocketHandler wsHandler, Map<String, Object> attributes) throws Exception {
        if (request instanceof ServletServerHttpRequest servletRequest) {
            HttpServletRequest httpServletRequest = servletRequest.getServletRequest();
            String ticket = httpServletRequest.getParameter("ticket");
            if (ticket != null && !ticket.trim().isEmpty()) {
                WebSocketTicketService.TicketEntry entry = ticketService.consumeTicket(ticket);
                if (entry != null) {
                    User user = userRepository.findByEmail(entry.email()).orElse(null);
                    if (user != null && user.getStatus() == com.aram.legalaid.enums.UserStatus.ACTIVE
                            && entry.tokenVersion() == user.getTokenVersion()) {
                        attributes.put("userId", user.getId());
                        attributes.put("role", user.getRole().name());
                        attributes.put("district", user.getDistrict() != null ? user.getDistrict() : "");
                        return true;
                    }
                }
            }
        }
        System.err.println("[WS HANDSHAKE REJECTED] Connection upgrade request rejected due to missing or invalid WS ticket.");
        response.setStatusCode(HttpStatus.UNAUTHORIZED);
        return false;
    }

    @Override
    public void afterHandshake(ServerHttpRequest request, ServerHttpResponse response,
                               WebSocketHandler wsHandler, Exception exception) {
    }
}
