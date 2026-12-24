package com.aram.legalaid.service;

import com.aram.legalaid.dto.GuideCasePreviewResponse;
import com.aram.legalaid.enums.*;
import com.aram.legalaid.exception.BadRequestException;
import com.aram.legalaid.exception.ForbiddenException;
import com.aram.legalaid.exception.ResourceNotFoundException;
import com.aram.legalaid.model.Complaint;
import com.aram.legalaid.model.User;
import com.aram.legalaid.repository.ComplaintRepository;
import com.aram.legalaid.repository.LegalGuideProfileRepository;
import com.aram.legalaid.repository.UserRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.*;

@Service
public class CaseDispatchService {

    public static final String STATUS_UNASSIGNED = "UNASSIGNED";
    public static final String STATUS_PENDING_ACCEPTANCE = "PENDING_ACCEPTANCE";
    public static final String STATUS_ACCEPTED = "ACCEPTED";
    public static final String STATUS_DECLINED = "DECLINED";
    public static final String STATUS_TIMED_OUT = "TIMED_OUT";

    private static final Set<ComplaintStatus> TERMINAL_STATUSES = Set.of(
            ComplaintStatus.RESOLVED,
            ComplaintStatus.RESOLVED_BY_GUIDE,
            ComplaintStatus.CLOSED,
            ComplaintStatus.CLOSED_BY_USER,
            ComplaintStatus.DELETED,
            ComplaintStatus.REJECTED
    );

    private final ComplaintRepository complaintRepository;
    private final UserRepository userRepository;
    private final LegalGuideProfileRepository guideProfileRepository;
    private final NotificationService notificationService;
    private final AuditLogService auditLogService;

    @Value("${app.dispatch.timeout-minutes.normal:120}")
    private int normalTimeoutMinutes;

    @Value("${app.dispatch.timeout-minutes.urgent:30}")
    private int urgentTimeoutMinutes;

    public CaseDispatchService(
            ComplaintRepository complaintRepository,
            UserRepository userRepository,
            LegalGuideProfileRepository guideProfileRepository,
            NotificationService notificationService,
            AuditLogService auditLogService
    ) {
        this.complaintRepository = complaintRepository;
        this.userRepository = userRepository;
        this.guideProfileRepository = guideProfileRepository;
        this.notificationService = notificationService;
        this.auditLogService = auditLogService;
    }

    public boolean isUrgent(Complaint c) {
        if (c == null) return false;
        return c.isEmergencyFlag()
                || c.isHighRisk()
                || c.getPriority() == PriorityLevel.HIGH
                || c.getPriority() == PriorityLevel.CRITICAL
                || c.getStatus() == ComplaintStatus.EMERGENCY;
    }

    public boolean isPendingAcceptance(Complaint c) {
        return c != null
                && c.getAssignedHelper() != null
                && STATUS_PENDING_ACCEPTANCE.equalsIgnoreCase(c.getAssignmentStatus());
    }

    public String resolveCanonicalStage(Complaint c) {
        if (c == null || c.getStatus() == null) return "SUBMITTED";
        ComplaintStatus s = c.getStatus();
        if (TERMINAL_STATUSES.contains(s)) return "RESOLVED";
        if (s == ComplaintStatus.IN_PROGRESS
                || s == ComplaintStatus.EVIDENCE_REVIEW
                || s == ComplaintStatus.ACTION_RECOMMENDED
                || s == ComplaintStatus.REFERRED_TO_AUTHORITY
                || s == ComplaintStatus.WAITING_FOR_CITIZEN) {
            return "IN_PROGRESS";
        }
        if (STATUS_ACCEPTED.equalsIgnoreCase(c.getAssignmentStatus())
                || s == ComplaintStatus.GUIDE_REVIEWING) {
            return "ACCEPTED";
        }
        if (c.getAssignedHelper() != null
                || s == ComplaintStatus.HELPER_ASSIGNED
                || s == ComplaintStatus.GUIDE_ASSIGNED) {
            return "ASSIGNED";
        }
        return "SUBMITTED";
    }

    public GuideCasePreviewResponse toGuidePreview(Complaint c) {
        boolean accepted = STATUS_ACCEPTED.equalsIgnoreCase(c.getAssignmentStatus())
                && !STATUS_PENDING_ACCEPTANCE.equalsIgnoreCase(c.getAssignmentStatus());
        return new GuideCasePreviewResponse(
                c.getId(),
                c.getComplaintCustomId(),
                c.getCategory(),
                c.getCategory() != null ? c.getCategory().getDisplayName() : "General Legal Aid",
                c.getDistrict(),
                c.getLanguage(),
                c.getPriority(),
                c.isSensitive() || c.isWomenSensitive(),
                c.getAssignmentStatus() != null ? c.getAssignmentStatus() : STATUS_UNASSIGNED,
                resolveCanonicalStage(c),
                c.getAssignedAt(),
                c.getAssignmentExpiresAt(),
                accepted,
                true
        );
    }

    @Transactional
    public Complaint assignCaseToHelper(Long complaintId, Long helperId, User actor) {
        Complaint complaint = complaintRepository.findByIdForUpdate(complaintId)
                .orElseThrow(() -> new ResourceNotFoundException("Complaint not found"));

        if (actor != null && actor.getRole() == Role.ADMIN
                && actor.getDistrict() != null
                && !actor.getDistrict().equalsIgnoreCase("GLOBAL")) {
            if (complaint.getDistrict() == null || !complaint.getDistrict().equalsIgnoreCase(actor.getDistrict())) {
                throw new ForbiddenException("Access Denied: You can only assign complaints in your own district (" + actor.getDistrict() + ").");
            }
        }

        if (TERMINAL_STATUSES.contains(complaint.getStatus())) {
            throw new BadRequestException("Cannot assign a closed or resolved complaint.");
        }

        User helper = userRepository.findById(helperId)
                .orElseThrow(() -> new ResourceNotFoundException("Legal Guide not found"));

        if (helper.getRole() != Role.HELPER) {
            throw new BadRequestException("Selected user is not a Legal Guide.");
        }
        if (helper.getStatus() != UserStatus.ACTIVE) {
            throw new BadRequestException("Cannot assign case to an inactive or suspended Legal Guide.");
        }
        if (!helper.isHelperVerified()) {
            throw new BadRequestException("Cannot assign case until this Legal Guide's identity and training are verified.");
        }
        if (!"AVAILABLE".equalsIgnoreCase(helper.getAvailabilityStatus())) {
            throw new BadRequestException("This Legal Guide is currently off duty and cannot receive new cases.");
        }
        if (actor != null && actor.getRole() == Role.ADMIN
                && actor.getDistrict() != null
                && !actor.getDistrict().equalsIgnoreCase("GLOBAL")) {
            if (helper.getDistrict() == null || !helper.getDistrict().equalsIgnoreCase(actor.getDistrict())) {
                throw new ForbiddenException("Access Denied: You can only assign Legal Guides from your own district (" + actor.getDistrict() + ").");
            }
        }

        // Prevent duplicate assignment race to the same guide while pending
        if (complaint.getAssignedHelper() != null
                && complaint.getAssignedHelper().getId().equals(helper.getId())
                && STATUS_PENDING_ACCEPTANCE.equalsIgnoreCase(complaint.getAssignmentStatus())) {
            throw new BadRequestException("This case is already waiting for this Legal Guide's response.");
        }

        User previousHelper = complaint.getAssignedHelper();
        if (previousHelper != null && !previousHelper.getId().equals(helper.getId())) {
            if (previousHelper.getCurrentActiveCases() > 0) {
                previousHelper.setCurrentActiveCases(previousHelper.getCurrentActiveCases() - 1);
                userRepository.save(previousHelper);
            }
            notificationService.create(
                    previousHelper,
                    "Case " + caseLabel(complaint) + " has been reassigned to another Legal Guide.",
                    NotificationType.IN_APP
            );
        }

        int timeoutMins = isUrgent(complaint) ? urgentTimeoutMinutes : normalTimeoutMinutes;
        LocalDateTime now = LocalDateTime.now();

        complaint.setAssignedHelper(helper);
        complaint.setStatus(ComplaintStatus.HELPER_ASSIGNED);
        complaint.setAssignmentStatus(STATUS_PENDING_ACCEPTANCE);
        complaint.setAssignedAt(now);
        complaint.setAssignmentExpiresAt(now.plusMinutes(timeoutMins));
        complaint.setAcceptedAt(null);
        complaint.setDeclinedAt(null);
        complaint.setDeclineReason(null);

        Complaint saved = complaintRepository.save(complaint);

        String actorEmail = actor != null ? actor.getEmail() : "system";
        auditLogService.log("COMPLAINT_ASSIGNED", actorEmail,
                "Assigned guide " + helper.getEmail() + " to case " + caseLabel(saved) + " (pending acceptance, expires in " + timeoutMins + "m)");

        // Notify only the assigned guide (with redacted summary — no citizen details before accept)
        notificationService.create(
                helper,
                "New " + (isUrgent(saved) ? "urgent " : "") + "case request in " + (saved.getDistrict() != null ? saved.getDistrict() : "your district")
                        + ". Please accept or decline within " + timeoutMins + " minutes.",
                NotificationType.IN_APP
        );

        // Urgent alert to district admin(s) as well
        if (isUrgent(saved)) {
            notifyDistrictAdmins(saved.getDistrict(),
                    "Urgent case " + caseLabel(saved) + " assigned (guide has " + timeoutMins + " minutes to respond).");
        }

        return saved;
    }

    @Transactional
    public Complaint acceptCase(Long complaintId, User helper) {
        Complaint complaint = complaintRepository.findByIdForUpdate(complaintId)
                .orElseThrow(() -> new ResourceNotFoundException("Complaint not found"));

        if (complaint.getAssignedHelper() == null || !complaint.getAssignedHelper().getId().equals(helper.getId())) {
            throw new ForbiddenException("You can only accept cases assigned to you.");
        }
        if (STATUS_ACCEPTED.equalsIgnoreCase(complaint.getAssignmentStatus())) {
            return complaint;
        }
        if (!STATUS_PENDING_ACCEPTANCE.equalsIgnoreCase(complaint.getAssignmentStatus())) {
            throw new BadRequestException("This case request is no longer awaiting your response.");
        }
        if (complaint.getAssignmentExpiresAt() != null && complaint.getAssignmentExpiresAt().isBefore(LocalDateTime.now())) {
            throw new BadRequestException("This case request has expired and was returned to the district admin.");
        }

        LocalDateTime now = LocalDateTime.now();
        complaint.setAssignmentStatus(STATUS_ACCEPTED);
        complaint.setAcceptedAt(now);
        complaint.setAcknowledgedAt(now);
        complaint.setAssignmentExpiresAt(null);
        complaint.setStatus(ComplaintStatus.IN_PROGRESS);
        Complaint saved = complaintRepository.save(complaint);

        helper.setCurrentActiveCases(Math.max(0, helper.getCurrentActiveCases()) + 1);
        userRepository.save(helper);

        auditLogService.log("CASE_ACCEPTED", helper.getEmail(), "Accepted case " + caseLabel(saved));

        if (saved.getUser() != null) {
            notificationService.create(
                    saved.getUser(),
                    "A Legal Guide has accepted your case (" + caseLabel(saved) + ") and is now reviewing it.",
                    NotificationType.IN_APP
            );
        }
        notifyDistrictAdmins(saved.getDistrict(),
                "Legal Guide " + helper.getName() + " accepted case " + caseLabel(saved) + ".");

        return saved;
    }

    @Transactional
    public Complaint declineCase(Long complaintId, User helper, String reason) {
        if (reason == null || reason.trim().length() < 3) {
            throw new BadRequestException("Please provide a short reason before declining this case.");
        }

        Complaint complaint = complaintRepository.findByIdForUpdate(complaintId)
                .orElseThrow(() -> new ResourceNotFoundException("Complaint not found"));

        if (complaint.getAssignedHelper() == null || !complaint.getAssignedHelper().getId().equals(helper.getId())) {
            throw new ForbiddenException("You can only decline cases assigned to you.");
        }
        if (!STATUS_PENDING_ACCEPTANCE.equalsIgnoreCase(complaint.getAssignmentStatus())) {
            throw new BadRequestException("Only pending case requests can be declined.");
        }

        LocalDateTime now = LocalDateTime.now();
        String trimmedReason = reason.trim();
        complaint.setLastDeclinedHelperId(helper.getId());
        complaint.setAssignedHelper(null);
        complaint.setAssignmentStatus(STATUS_DECLINED);
        complaint.setDeclinedAt(now);
        complaint.setDeclineReason(trimmedReason);
        complaint.setAssignmentExpiresAt(null);
        complaint.setStatus(ComplaintStatus.ASSIGNMENT_PENDING);

        Complaint saved = complaintRepository.save(complaint);

        auditLogService.log("CASE_DECLINED", helper.getEmail(),
                "Declined case " + caseLabel(saved) + ". Reason: " + trimmedReason);

        notifyDistrictAdmins(saved.getDistrict(),
                "Case " + caseLabel(saved) + " was declined by a guide and returned to your queue for reassignment.");

        return saved;
    }

    @Scheduled(fixedRate = 60000)
    @Transactional
    public int processExpiredAssignments() {
        List<Complaint> expired = complaintRepository
                .findByAssignmentStatusAndAssignmentExpiresAtBefore(STATUS_PENDING_ACCEPTANCE, LocalDateTime.now());
        if (expired.isEmpty()) return 0;

        int count = 0;
        for (Complaint c : expired) {
            Complaint locked = complaintRepository.findByIdForUpdate(c.getId()).orElse(null);
            if (locked == null || !STATUS_PENDING_ACCEPTANCE.equalsIgnoreCase(locked.getAssignmentStatus())) {
                continue;
            }
            if (locked.getAssignmentExpiresAt() != null && locked.getAssignmentExpiresAt().isAfter(LocalDateTime.now())) {
                continue;
            }
            User prev = locked.getAssignedHelper();
            locked.setLastDeclinedHelperId(prev != null ? prev.getId() : null);
            locked.setAssignedHelper(null);
            locked.setAssignmentStatus(STATUS_TIMED_OUT);
            locked.setAssignmentExpiresAt(null);
            locked.setStatus(ComplaintStatus.ASSIGNMENT_PENDING);
            complaintRepository.save(locked);

            if (prev != null) {
                notificationService.create(
                        prev,
                        "Case request " + caseLabel(locked) + " expired and returned to the district admin.",
                        NotificationType.IN_APP
                );
            }
            notifyDistrictAdmins(locked.getDistrict(),
                    "Case " + caseLabel(locked) + " timed out with no guide response and needs reassignment.");
            auditLogService.log("CASE_ASSIGNMENT_TIMEOUT", "system",
                    "Returned unanswered case " + caseLabel(locked) + " to district queue");
            count++;
        }
        return count;
    }

    @Transactional
    public int releaseOpenCasesForDisabledGuide(User guide, String actorEmail) {
        if (guide == null || guide.getId() == null) return 0;
        List<Complaint> openCases = complaintRepository
                .findByAssignedHelperIdAndStatusNotIn(guide.getId(), TERMINAL_STATUSES);
        int released = 0;
        for (Complaint c : openCases) {
            Complaint locked = complaintRepository.findByIdForUpdate(c.getId()).orElse(null);
            if (locked == null) continue;
            locked.setAssignedHelper(null);
            locked.setAssignmentStatus(STATUS_UNASSIGNED);
            locked.setAssignmentExpiresAt(null);
            locked.setStatus(ComplaintStatus.ASSIGNMENT_PENDING);
            complaintRepository.save(locked);
            notifyDistrictAdmins(locked.getDistrict(),
                    "Guide disabled — open case " + caseLabel(locked) + " returned to your queue for reassignment.");
            released++;
        }
        guide.setCurrentActiveCases(0);
        guide.setAvailabilityStatus("UNAVAILABLE");
        userRepository.save(guide);
        guideProfileRepository.findByUserId(guide.getId()).ifPresent(gp -> {
            gp.setAvailable(false);
            guideProfileRepository.save(gp);
        });
        if (released > 0) {
            auditLogService.log("GUIDE_CASES_RELEASED", actorEmail,
                    "Released " + released + " open case(s) from disabled guide " + guide.getEmail());
        }
        return released;
    }

    private void notifyDistrictAdmins(String district, String message) {
        List<User> recipients = new ArrayList<>();
        if (district != null && !district.isBlank()) {
            userRepository.findByRoleAndDistrict(Role.ADMIN, district).stream()
                    .filter(u -> u.getStatus() == UserStatus.ACTIVE)
                    .forEach(recipients::add);
        }
        // If no active district admin exists, escalate to Super Admin(s) so no case is ever lost
        if (recipients.isEmpty()) {
            userRepository.findByRole(Role.SUPER_ADMIN).stream()
                    .filter(u -> u.getStatus() == UserStatus.ACTIVE)
                    .forEach(recipients::add);
        }
        for (User r : recipients) {
            try {
                notificationService.create(r, message, NotificationType.IN_APP);
            } catch (Exception ignored) {}
        }
    }

    private String caseLabel(Complaint c) {
        return c.getComplaintCustomId() != null ? c.getComplaintCustomId() : ("#" + c.getId());
    }
}
