package com.aram.legalaid.controller;

import com.aram.legalaid.model.SupportTicket;
import com.aram.legalaid.repository.SupportTicketRepository;
import com.aram.legalaid.service.EmailService;
import com.aram.legalaid.service.MongoLogService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.security.Principal;
import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@RestController
@RequestMapping("/api/support")
public class ContactController {

    private final EmailService emailService;
    private final SupportTicketRepository supportTicketRepository;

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

        // 1. Save to primary SQL database first
        SupportTicket ticket = new SupportTicket();
        ticket.setReferenceCode(refCode);
        ticket.setName(name.trim());
        ticket.setEmail(email.trim().toLowerCase());
        ticket.setSubject(finalSubject);
        ticket.setMessage(message.trim());
        ticket.setStatus("OPEN");
        ticket.setEmailStatus(emailService.isMailConfigured() ? "SENT" : "FAILED_MAIL_NOT_CONFIGURED");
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

        // 3. Dispatch Email if configured
        if (emailService.isMailConfigured()) {
            try {
                emailService.sendContactSupportEmail(saved.getEmail(), saved.getName(), saved.getSubject(), saved.getMessage());
            } catch (Exception e) {
                saved.setEmailStatus("FAILED");
                supportTicketRepository.save(saved);
            }
        }

        return ResponseEntity.ok(Map.of(
            "success", true,
            "referenceCode", saved.getReferenceCode(),
            "ticketId", saved.getId(),
            "emailStatus", saved.getEmailStatus(),
            "message", "Support request saved (Reference: " + saved.getReferenceCode() + ")."
        ));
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
}
