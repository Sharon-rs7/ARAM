package com.aram.legalaid.controller;

import com.aram.legalaid.model.User;
import com.aram.legalaid.security.WebSocketTicketService;
import com.aram.legalaid.service.UserService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

@RestController
@RequestMapping("/api/ws")
public class WebSocketTicketController {

    private final WebSocketTicketService ticketService;
    private final UserService userService;

    public WebSocketTicketController(WebSocketTicketService ticketService, UserService userService) {
        this.ticketService = ticketService;
        this.userService = userService;
    }

    @PostMapping("/ticket")
    public ResponseEntity<Map<String, Object>> issueWebSocketTicket() {
        User user = userService.currentUser();
        String ticket = ticketService.issueTicket(user.getEmail(), user.getTokenVersion());
        return ResponseEntity.ok(Map.of(
                "ticket", ticket,
                "expiresInSeconds", 30
        ));
    }
}
