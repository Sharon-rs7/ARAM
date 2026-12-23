package com.aram.legalaid.service;

import com.aram.legalaid.enums.EmailTemplateType;
import jakarta.mail.internet.MimeMessage;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.stereotype.Service;
import org.springframework.web.util.HtmlUtils;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.CompletableFuture;

@Service
public class EmailService {

    private static final Logger log = LoggerFactory.getLogger(EmailService.class);

    private final JavaMailSender mailSender;
    private final EmailTemplateService templateService;

    @Value("${app.mail.enabled:true}")
    private boolean mailEnabled;

    @Value("${spring.mail.username:ouraramsupport@gmail.com}")
    private String mailFrom;

    @Value("${app.mail.from-name:ARAM Legal Assistance}")
    private String mailFromName;

    public EmailService(@Autowired(required = false) JavaMailSender mailSender,
                        EmailTemplateService templateService) {
        this.mailSender = mailSender;
        this.templateService = templateService;
    }

    public boolean isMailConfigured() {
        return mailEnabled && mailSender != null;
    }

    private static String escapeHtml(String value) {
        return value == null ? "" : HtmlUtils.htmlEscape(value);
    }

    private static String maskEmail(String email) {
        if (email == null || email.isBlank()) return "***";
        int at = email.indexOf('@');
        if (at <= 1) return "***" + (at >= 0 ? email.substring(at) : "");
        return email.charAt(0) + "***" + email.substring(at);
    }

    private void recordEmailOutbox(String to, String subject, EmailTemplateType type, String htmlContent, String status, String note) {
        try {
            Path logDir = Path.of("target", "logs");
            Files.createDirectories(logDir);
            String maskedTo = maskEmail(to);
            String entry = String.format("[%s] STATUS=%s | TYPE=%s | TO=%s | SUBJ=%s | NOTE=%s%n",
                    java.time.LocalDateTime.now(), status, type, maskedTo, subject, note != null ? note : "OK");
            Files.writeString(logDir.resolve("email_outbox.log"), entry,
                    java.nio.file.StandardOpenOption.CREATE, java.nio.file.StandardOpenOption.APPEND);

            String json = String.format("{\"timestamp\":\"%s\",\"status\":\"%s\",\"type\":\"%s\",\"to\":\"%s\",\"subject\":\"%s\",\"note\":\"%s\"}",
                    java.time.LocalDateTime.now(), status, type, 
                    maskedTo.replace("\"", "\\\""), 
                    subject != null ? subject.replace("\"", "\\\"") : "", 
                    note != null ? note.replace("\"", "\\\"").replace("\n", " ") : "");
            Files.writeString(logDir.resolve("last_email.json"), json);
        } catch (Exception ex) {
            log.warn("Could not write outbox log: {}", ex.getMessage());
        }
    }

    private CompletableFuture<Boolean> sendEmailAsync(String to, String subject, EmailTemplateType type, Map<String, String> variables) {
        if (to == null || to.trim().isEmpty()) {
            log.warn("Cannot send transactional email: Recipient 'to' address is null or empty for type {}", type);
            return CompletableFuture.completedFuture(false);
        }

        // Run in background thread to prevent blocking transactional requests
        return CompletableFuture.supplyAsync(() -> {
            String htmlContent = "";
            try {
                htmlContent = templateService.buildEmail(type, variables);
            } catch (Exception te) {
                log.error("Failed to build HTML template for email [Type: {}]: {}", type, te.getMessage());
                return false;
            }

            if (!mailEnabled || mailSender == null) {
                log.info("Email sending disabled or mail sender unconfigured. Recorded outbox [Type: {}, To: {}]", type, maskEmail(to));
                recordEmailOutbox(to, subject, type, htmlContent, "OUTBOX_SIMULATED", "Mail sender disabled or null JavaMailSender");
                return false;
            }

            int maxAttempts = 2;
            Exception lastException = null;
            for (int attempt = 1; attempt <= maxAttempts; attempt++) {
                try {
                    MimeMessage mimeMessage = mailSender.createMimeMessage();
                    MimeMessageHelper helper = new MimeMessageHelper(mimeMessage, true, "UTF-8");

                    helper.setFrom(mailFromName + " <" + mailFrom + ">");
                    helper.setTo(to.trim());
                    helper.setSubject(subject);
                    helper.setText(htmlContent, true);

                    mailSender.send(mimeMessage);
                    log.info("Email of type {} successfully sent via SMTP to: {}", type, maskEmail(to));
                    recordEmailOutbox(to, subject, type, htmlContent, "SENT", "SMTP 250 OK (attempt " + attempt + ")");
                    return true;
                } catch (Exception e) {
                    lastException = e;
                    if (attempt < maxAttempts) {
                        try {
                            Thread.sleep(500L);
                        } catch (InterruptedException ie) {
                            Thread.currentThread().interrupt();
                            break;
                        }
                    }
                }
            }
            String errorMsg = lastException != null && lastException.getMessage() != null
                    ? lastException.getMessage()
                    : "Unknown SMTP exception";
            log.error("Failed to send transactional email [Type: {}] to {} after {} attempts. Reason: {}",
                    type, maskEmail(to), maxAttempts, errorMsg);
            recordEmailOutbox(to, subject, type, htmlContent, "FAILED_OUTBOX_PRESERVED", errorMsg);
            return false;
        });
    }

    public void sendOtpEmail(String to, String userName, String otp) {
        Map<String, String> vars = new HashMap<>();
        vars.put("userName", escapeHtml(userName));
        vars.put("message", "Your ARAM verification code is:");
        vars.put("actionOrOtp", escapeHtml(otp));
        vars.put("importantInfo", "<strong>For your security:</strong><br>- Never share this code with anyone.<br>- ARAM Support will never ask for your OTP.");

        sendEmailAsync(to, "ARAM — Your Email Verification Code", EmailTemplateType.EMAIL_VERIFICATION_OTP, vars);
    }

    public void sendAccountVerifiedEmail(String to, String userName) {
        Map<String, String> vars = new HashMap<>();
        vars.put("userName", escapeHtml(userName));
        vars.put("message", "Your email address has been successfully verified.<br><br>Your ARAM account is now ready.<br>You can securely complete your profile and access ARAM's legal assistance services.");

        sendEmailAsync(to, "Welcome to ARAM — Your Account Has Been Verified", EmailTemplateType.ACCOUNT_VERIFIED, vars);
    }

    public void sendComplaintSubmittedEmail(String to, String userName, String complaintCustomId, String district, String state) {
        String safeName = escapeHtml((userName != null && !userName.trim().isEmpty()) ? userName.trim() : "Citizen");
        String safeId = escapeHtml((complaintCustomId != null && !complaintCustomId.trim().isEmpty()) ? complaintCustomId.trim() : "ARAM-GRIEVANCE");
        String safeDistrict = escapeHtml((district != null && !district.trim().isEmpty()) ? district.trim() : "Tamil Nadu");
        String safeState = escapeHtml((state != null && !state.trim().isEmpty()) ? state.trim() : "Tamil Nadu");

        Map<String, String> vars = new HashMap<>();
        vars.put("userName", safeName);
        vars.put("message", "Your complaint has been successfully registered with ARAM.<br><br>" +
                "<strong>Complaint ID:</strong> " + safeId + "<br>" +
                "<strong>Location:</strong> " + safeDistrict + ", " + safeState + "<br>" +
                "<strong>Current Status:</strong> Submitted<br><br>" +
                "Your complaint is now being processed through the ARAM assistance workflow. You can track the status from your ARAM dashboard.");

        sendEmailAsync(to, "ARAM Complaint Registered — " + safeId, EmailTemplateType.COMPLAINT_SUBMITTED, vars);
    }

    public void sendGuideAssignedEmail(String to, String userName, String complaintCustomId, String guideName) {
        Map<String, String> vars = new HashMap<>();
        vars.put("userName", escapeHtml(userName));
        vars.put("message", "An ARAM Legal Guide has been assigned to your complaint.<br><br>" +
                "<strong>Complaint ID:</strong> " + escapeHtml(complaintCustomId) + "<br>" +
                "<strong>Your assigned Guide:</strong> " + escapeHtml(guideName) + "<br><br>" +
                "Your case is now available to the assigned Guide through the secure ARAM platform. You can view updates from your dashboard.");

        sendEmailAsync(to, "ARAM — Legal Guide Assigned to Your Case", EmailTemplateType.GUIDE_ASSIGNED, vars);
    }

    public void sendAdminNewRequestEmail(String to, String adminName, String complaintCustomId, String district, String state, String language, String category) {
        Map<String, String> vars = new HashMap<>();
        vars.put("userName", escapeHtml(adminName));
        vars.put("message", "A citizen has requested assistance from an ARAM Legal Guide.<br><br>" +
                "<strong>Complaint:</strong> " + escapeHtml(complaintCustomId) + "<br>" +
                "<strong>Region:</strong> " + escapeHtml(district) + ", " + escapeHtml(state) + "<br>" +
                "<strong>Language:</strong> " + escapeHtml(language) + "<br>" +
                "<strong>Category:</strong> " + escapeHtml(category) + "<br>" +
                "<strong>Guide request:</strong> YES<br><br>" +
                "Please review the case and available AI recommendations through the ARAM Admin Dashboard.");

        sendEmailAsync(to, "ARAM — New Legal Guide Request | " + escapeHtml(complaintCustomId), EmailTemplateType.GUIDE_REQUEST_RECEIVED, vars);
    }

    public void sendGuideNewCaseEmail(String to, String guideName, String complaintCustomId, String category, String district, String language) {
        Map<String, String> vars = new HashMap<>();
        vars.put("userName", escapeHtml(guideName));
        vars.put("message", "A new case has been assigned to you through ARAM.<br><br>" +
                "<strong>Complaint ID:</strong> " + escapeHtml(complaintCustomId) + "<br>" +
                "<strong>Category:</strong> " + escapeHtml(category) + "<br>" +
                "<strong>Region:</strong> " + escapeHtml(district) + "<br>" +
                "<strong>Language:</strong> " + escapeHtml(language) + "<br><br>" +
                "Please review the case details through your secure ARAM Guide Dashboard.<br>" +
                "<em>Note: Do not include unnecessary sensitive complaint information directly inside the email. Use the dashboard for complete case information.</em>");

        sendEmailAsync(to, "ARAM — New Case Assigned | " + escapeHtml(complaintCustomId), EmailTemplateType.GUIDE_NEW_CASE, vars);
    }

    public void sendPasswordResetOtpEmail(String to, String userName, String otp) {
        Map<String, String> vars = new HashMap<>();
        vars.put("userName", escapeHtml(userName));
        vars.put("message", "We received a request to reset your ARAM account password.<br>Your verification code is:");
        vars.put("actionOrOtp", escapeHtml(otp));
        vars.put("importantInfo", "This code expires in 5 minutes. If you did not request a password reset, please ignore this email.");

        sendEmailAsync(to, "ARAM — Password Reset Verification Code", EmailTemplateType.PASSWORD_RESET_OTP, vars);
    }

    public void sendPasswordChangedEmail(String to, String userName) {
        Map<String, String> vars = new HashMap<>();
        vars.put("userName", escapeHtml(userName));
        vars.put("message", "Your ARAM account password was recently changed.<br><br>" +
                "If you did not perform this action, please secure your account immediately through the ARAM platform.");
        vars.put("importantInfo", "Contact: <a href=\"mailto:" + escapeHtml(mailFrom) + "\">" + escapeHtml(mailFrom) + "</a>");

        sendEmailAsync(to, "ARAM Security Alert", EmailTemplateType.SECURITY_ALERT, vars);
    }

    public void sendContactSupportEmail(String fromEmail, String fromName, String subject, String message) {
        sendContactSupportEmailWithResult(fromEmail, fromName, subject, message, null);
    }

    public CompletableFuture<Boolean> sendContactSupportEmailWithResult(
            String fromEmail, String fromName, String subject, String message, String adminInboxLink) {
        Map<String, String> vars = new HashMap<>();
        vars.put("userName", "ARAM Support Team");
        String linkHtml = (adminInboxLink != null && !adminInboxLink.isBlank())
                ? "<br><br><strong>Admin Support Inbox (Login Required):</strong> <a href=\"" + escapeHtml(adminInboxLink) + "\">" + escapeHtml(adminInboxLink) + "</a>"
                : "";
        vars.put("message", "You received a new contact support message:<br><br>" +
                "<strong>Name:</strong> " + escapeHtml(fromName) + "<br>" +
                "<strong>Email:</strong> " + escapeHtml(fromEmail) + "<br>" +
                "<strong>Subject:</strong> " + escapeHtml(subject) + "<br><br>" +
                "<strong>Message:</strong><br>" + escapeHtml(message) + linkHtml);

        return sendEmailAsync(mailFrom, "[ARAM Contact Support] " + escapeHtml(subject), EmailTemplateType.SECURITY_ALERT, vars);
    }

    public void sendComplaintStatusUpdateEmail(String to, String userName, String complaintCustomId, String oldStatus, String newStatus) {
        Map<String, String> vars = new HashMap<>();
        vars.put("userName", escapeHtml(userName));
        vars.put("message", "The status of your ARAM complaint has been updated.<br><br>" +
                "<strong>Complaint ID:</strong> " + escapeHtml(complaintCustomId) + "<br>" +
                "<strong>Previous Status:</strong> " + escapeHtml(oldStatus) + "<br>" +
                "<strong>New Status:</strong> <span style=\"color: #1e4b8f; font-weight: bold;\">" + escapeHtml(newStatus) + "</span><br><br>" +
                "You can log in to your ARAM Citizen Dashboard to view updated next steps or communicate with your assigned Legal Guide.");

        sendEmailAsync(to, "ARAM Status Update — Complaint " + escapeHtml(complaintCustomId), EmailTemplateType.COMPLAINT_STATUS_UPDATED, vars);
    }

    public void sendCaseResolvedEmail(String to, String userName, String complaintCustomId, String resolutionSummary) {
        String safeSummary = (resolutionSummary != null && !resolutionSummary.isEmpty())
                ? escapeHtml(resolutionSummary)
                : "Legal guidance and grievance resolution successfully completed.";
        Map<String, String> vars = new HashMap<>();
        vars.put("userName", escapeHtml(userName));
        vars.put("message", "Your complaint has been marked as <strong>RESOLVED</strong>.<br><br>" +
                "<strong>Complaint ID:</strong> " + escapeHtml(complaintCustomId) + "<br>" +
                "<strong>Resolution Summary:</strong> " + safeSummary + "<br><br>" +
                "Thank you for using ARAM Legal Assistance. Please log in to download your final resolution summary or rate your Legal Guide.");

        sendEmailAsync(to, "ARAM — Case Resolved | " + escapeHtml(complaintCustomId), EmailTemplateType.CASE_RESOLVED, vars);
    }

    public void sendEscalationAlertEmail(String to, String recipientName, String complaintCustomId, String reason, String district) {
        Map<String, String> vars = new HashMap<>();
        vars.put("userName", escapeHtml(recipientName));
        vars.put("message", "<strong>URGENT ESCALATION NOTICE:</strong> A complaint in your jurisdiction requires immediate administrative / legal-aid review.<br><br>" +
                "<strong>Complaint ID:</strong> " + escapeHtml(complaintCustomId) + "<br>" +
                "<strong>District:</strong> " + escapeHtml(district) + "<br>" +
                "<strong>Escalation Reason:</strong> " + escapeHtml(reason) + "<br><br>" +
                "Please access your secure ARAM Admin Dashboard to inspect case files and coordinate legal aid.");

        sendEmailAsync(to, "URGENT: ARAM Case Escalation Notice — " + escapeHtml(complaintCustomId), EmailTemplateType.ESCALATION_ALERT, vars);
    }

    public void sendGuideInvitationEmail(String to, String userName, String district, String inviteLink) {
        Map<String, String> vars = new HashMap<>();
        vars.put("userName", escapeHtml(userName));
        vars.put("message", "You have been invited to join ARAM as a Legal Guide for the region: <strong>" + escapeHtml(district) + "</strong>.<br><br>" +
                "Please click the button below to accept your invitation, choose your new password, and activate your account.");
        vars.put("actionOrOtp", escapeHtml(inviteLink));
        vars.put("importantInfo", "<strong>This invitation link is valid for 7 days.</strong> If you were not expecting this invitation, you can safely ignore this email.");

        sendEmailAsync(to, "ARAM Legal Assistance — Legal Guide Invitation", EmailTemplateType.GUIDE_INVITATION, vars);
    }

    public void sendAdminInvitationEmail(String to, String userName, String district, String inviteLink) {
        Map<String, String> vars = new HashMap<>();
        vars.put("userName", escapeHtml(userName));
        vars.put("message", "Welcome to ARAM Legal Assistance. You have been invited to join ARAM as a Regional Administrator for <strong>" + escapeHtml(district) + " District</strong>.<br><br>" +
                "Please click the button below to activate your account, choose your secure password, and get started.");
        vars.put("actionOrOtp", escapeHtml(inviteLink));
        vars.put("importantInfo", "<strong>This activation link is valid for 24 hours.</strong> If you were not expecting this invitation, you can safely ignore this email.");

        sendEmailAsync(to, "Welcome to ARAM — Activate Your Regional Admin Account", EmailTemplateType.ADMIN_INVITATION, vars);
    }

    public void sendAccountActivatedEmail(String to, String userName, String roleName) {
        Map<String, String> vars = new HashMap<>();
        vars.put("userName", escapeHtml(userName));
        vars.put("message", "Your ARAM account has been successfully activated as a <strong>" + escapeHtml(roleName) + "</strong>.<br><br>" +
                "You can now log in using your registered email and the password you configured.");
        vars.put("importantInfo", "If you did not perform this action, please contact the ARAM Support Team immediately at " + escapeHtml(mailFrom) + ".");

        sendEmailAsync(to, "ARAM Account Activated Successfully", EmailTemplateType.ACCOUNT_VERIFIED, vars);
    }

    public void sendAuditAlertEmail(String to, String details) {
        Map<String, String> vars = new HashMap<>();
        vars.put("userName", "ARAM Security Team");
        vars.put("message", "<strong>CRITICAL SECURITY ALERT:</strong> The daily ARAM Blockchain Integrity Monitor has detected corruption or unauthorized modifications in the complaint blockchain audit ledger!<br><br>" +
                "<strong>Audit Analysis Details:</strong><br>" + escapeHtml(details));
        vars.put("importantInfo", "Please inspect the database blocks and audit logs immediately to identify the tampering source.");

        sendEmailAsync(to, "CRITICAL: ARAM Blockchain Audit Corruption Alert", EmailTemplateType.SECURITY_ALERT, vars);
    }

    public void sendVolunteerReportEmail(String to, String recipientName, String subject, String summaryBody) {
        Map<String, String> vars = new HashMap<>();
        vars.put("userName", escapeHtml(recipientName != null ? recipientName : "Super Admin"));
        vars.put("message", "<strong>ARAM Volunteer &amp; Legal Guide Operations Report</strong><br><br>" +
                escapeHtml(summaryBody).replace("\n", "<br>"));
        vars.put("importantInfo", "Delivered to ARAM Owners / Super Admins and Support (" + escapeHtml(mailFrom) + ").");

        sendEmailAsync(to, subject, EmailTemplateType.SECURITY_ALERT, vars);
    }
}
