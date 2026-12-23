package com.aram.legalaid.controller;

import com.aram.legalaid.model.SupportTicket;
import com.aram.legalaid.repository.SupportTicketRepository;
import com.aram.legalaid.service.EmailService;
import com.aram.legalaid.service.MongoLogService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.security.Principal;
import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

@RestController
@RequestMapping("/api/support")
public class ContactController {

    private static final Set<String> ALLOWED_STATUSES = Set.of("OPEN", "IN_PROGRESS", "REPLIED", "CLOSED");

    private final EmailService emailService;
    private final SupportTicketRepository supportTicketRepository;

    @Value("${app.frontend.url:http://localhost:5173}")
    private String frontendUrl;

    @Autowired(required = false)
    private MongoLogService mongoLogService;

    public ContactController(EmailService emailService, SupportTicketRepository supportTicketRepository) {
        this.emailService = emailService;
        this.supportTicketRepository = supportTicketRepository;
    }

    @PostMapping("/contact")
    public ResponseEntity<Map<String, Object>> handleContactForm(@RequestBody Map<String, String> body) {
        String name = body.get("name");
        String email = body.get("email");
        String subject = body.get("subject");
        String message = body.get("message");

        if (name == null || email == null || message == null ||
                name.trim().isEmpty() || email.trim().isEmpty() || message.trim().isEmpty()) {
            return ResponseEntity.badRequest().body(Map.of(
                "success", false,
                "message", "Name, email, and message are required."
            ));
        }

        String finalSubject = (subject == null || subject.trim().isEmpty()) ? "General Inquiry" : subject.trim();
        String refCode = "SUP-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase();

        // 1. Always save to primary SQL database first with PENDING email status
        SupportTicket ticket = new SupportTicket();
        ticket.setReferenceCode(refCode);
        ticket.setName(name.trim());
        ticket.setEmail(email.trim().toLowerCase());
        ticket.setSubject(finalSubject);
        ticket.setMessage(message.trim());
        ticket.setStatus("OPEN");
        ticket.setEmailStatus("PENDING");
        SupportTicket saved = supportTicketRepository.save(ticket);

        // 2. Optional MongoDB mirror log
        if (mongoLogService != null) {
            Map<String, Object> logData = new HashMap<>();
            logData.put("referenceCode", refCode);
            logData.put("name", saved.getName());
            logData.put("email", saved.getEmail());
            logData.put("subject", saved.getSubject());
            logData.put("timestamp", java.time.Instant.now().toString());
            mongoLogService.log("contact_inquiries", logData);
        }

        // 3. Dispatch Email asynchronously and record the real send result (SENT or FAILED)
        dispatchSupportEmailAsync(saved);

        return ResponseEntity.ok(Map.of(
            "success", true,
            "referenceCode", saved.getReferenceCode(),
            "ticketId", saved.getId(),
            "emailStatus", saved.getEmailStatus(),
            "message", "Support request saved (Reference: " + saved.getReferenceCode() + ")."
        ));
    }

    private void dispatchSupportEmailAsync(SupportTicket saved) {
        if (!emailService.isMailConfigured()) {
            saved.setEmailStatus("FAILED");
            supportTicketRepository.save(saved);
            return;
        }
        String inboxLink = frontendUrl + "/admin/support-inbox?ticket=" + saved.getReferenceCode();
        emailService.sendContactSupportEmailWithResult(
                saved.getEmail(), saved.getName(), saved.getSubject(), saved.getMessage(), inboxLink
        ).whenComplete((sent, ex) -> {
            try {
                supportTicketRepository.findById(saved.getId()).ifPresent(fresh -> {
                    fresh.setEmailStatus((ex == null && Boolean.TRUE.equals(sent)) ? "SENT" : "FAILED");
                    supportTicketRepository.save(fresh);
                });
            } catch (Exception ignored) {
            }
        });
    }

    @GetMapping("/admin/tickets")
    @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN')")
    public ResponseEntity<List<SupportTicket>> listTickets() {
        return ResponseEntity.ok(supportTicketRepository.findAllByOrderByCreatedAtDesc());
    }

    @PostMapping("/admin/tickets/{id}/reply")
    @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN')")
    public ResponseEntity<SupportTicket> replyToTicket(
            @PathVariable Long id,
            @RequestBody Map<String, String> body,
            Principal principal) {
        SupportTicket ticket = supportTicketRepository.findById(id)
                .orElseThrow(() -> new com.aram.legalaid.exception.ResourceNotFoundException("Support ticket not found"));
        String reply = body.get("reply");
        if (reply == null || reply.trim().isEmpty()) {
            throw new com.aram.legalaid.exception.BadRequestException("Reply text is required");
        }
        ticket.setAdminReply(reply.trim());
        ticket.setStatus("REPLIED");
        ticket.setRepliedBy(principal != null ? principal.getName() : "admin");
        ticket.setRepliedAt(LocalDateTime.now());
        return ResponseEntity.ok(supportTicketRepository.save(ticket));
    }

    @PatchMapping("/admin/tickets/{id}/status")
    @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN')")
    public ResponseEntity<SupportTicket> updateTicketStatus(
            @PathVariable Long id,
            @RequestBody Map<String, String> body) {
        SupportTicket ticket = supportTicketRepository.findById(id)
                .orElseThrow(() -> new com.aram.legalaid.exception.ResourceNotFoundException("Support ticket not found"));
        String nextStatus = String.valueOf(body.getOrDefault("status", "")).trim().toUpperCase();
        if (!ALLOWED_STATUSES.contains(nextStatus)) {
            throw new com.aram.legalaid.exception.BadRequestException("Invalid ticket status. Allowed: " + ALLOWED_STATUSES);
        }
        ticket.setStatus(nextStatus);
        return ResponseEntity.ok(supportTicketRepository.save(ticket));
    }

    @PostMapping("/admin/tickets/{id}/retry-email")
    @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN')")
    public ResponseEntity<SupportTicket> retryTicketEmail(@PathVariable Long id) {
        SupportTicket ticket = supportTicketRepository.findById(id)
                .orElseThrow(() -> new com.aram.legalaid.exception.ResourceNotFoundException("Support ticket not found"));
        ticket.setEmailStatus("PENDING");
        SupportTicket saved = supportTicketRepository.save(ticket);
        dispatchSupportEmailAsync(saved);
        return ResponseEntity.ok(supportTicketRepository.findById(id).orElse(saved));
    }
}
