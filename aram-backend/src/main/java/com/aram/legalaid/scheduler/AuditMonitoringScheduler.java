package com.aram.legalaid.scheduler;

import com.aram.legalaid.enums.Role;
import com.aram.legalaid.enums.UserStatus;
import com.aram.legalaid.model.User;
import com.aram.legalaid.repository.UserRepository;
import com.aram.legalaid.service.BlockchainService;
import com.aram.legalaid.service.EmailService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

@Component
public class AuditMonitoringScheduler {
    private static final Logger log = LoggerFactory.getLogger(AuditMonitoringScheduler.class);

    private final BlockchainService blockchainService;
    private final EmailService emailService;
    private final UserRepository userRepository;

    @Value("${app.support.email:${SPRING_MAIL_USERNAME:ouraramsupport@gmail.com}}")
    private String supportEmail;

    public AuditMonitoringScheduler(BlockchainService blockchainService, EmailService emailService, UserRepository userRepository) {
        this.blockchainService = blockchainService;
        this.emailService = emailService;
        this.userRepository = userRepository;
    }

    // Run audit integrity check once a day at 2:00 AM, configurable by cron property
    @Scheduled(cron = "${app.audit.scheduler.cron:0 0 2 * * ?}")
    public void runDailyAuditCheck() {
        log.info("Starting scheduled blockchain audit integrity verification...");
        boolean isValid = blockchainService.verifyFullChain();
        if (!isValid) {
            log.error("CRITICAL: Blockchain audit chain tampering detected!");
            String details = "Tampering detected in blockchain blocks sequence. The hash link chain is broken or a block payload hash has been modified.";

            Set<String> recipients = collectGovernanceRecipients();
            for (String recipient : recipients) {
                emailService.sendAuditAlertEmail(recipient, details);
            }
        } else {
            log.info("Blockchain audit chain verification completed successfully. Status: SECURE.");
        }
    }

    // Daily Volunteer & Legal Guide governance summary sent to all Super Admins and ARAM Support
    @Scheduled(cron = "${app.volunteer.report.cron:0 0 8 * * ?}")
    public int runDailyVolunteerReport() {
        List<User> volunteers = userRepository.findByRole(Role.HELPER);
        long totalVolunteers = volunteers.size();
        long verifiedActive = volunteers.stream()
                .filter(v -> v.getStatus() == UserStatus.ACTIVE && v.isHelperVerified())
                .count();
        long pendingVerification = volunteers.stream()
                .filter(v -> !v.isHelperVerified())
                .count();
        long womenTrained = volunteers.stream()
                .filter(User::isWomenSupportTrained)
                .count();

        String summary = String.format(
                "Total Registered Legal Guides / Volunteers: %d\n" +
                "Verified & Active Guides: %d\n" +
                "Pending Verification: %d\n" +
                "Women-Support Trained Guides: %d",
                totalVolunteers, verifiedActive, pendingVerification, womenTrained
        );

        Set<String> recipients = collectGovernanceRecipients();
        for (String email : recipients) {
            emailService.sendVolunteerReportEmail(
                    email,
                    "ARAM Governance & Support",
                    "ARAM Daily Volunteer & Legal Guide Report",
                    summary
            );
        }
        log.info("Dispatched daily volunteer summary report to {} governance/support recipient(s).", recipients.size());
        return recipients.size();
    }

    public Set<String> collectGovernanceRecipients() {
        Set<String> emails = new LinkedHashSet<>();
        for (User admin : userRepository.findByRole(Role.SUPER_ADMIN)) {
            if (admin.getEmail() != null && !admin.getEmail().isBlank()) {
                emails.add(admin.getEmail().trim().toLowerCase());
            }
        }
        if (supportEmail != null && !supportEmail.isBlank()) {
            emails.add(supportEmail.trim().toLowerCase());
        }
        return emails;
    }
}
