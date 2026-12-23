package com.aram.legalaid.service;

import com.aram.legalaid.dto.*;
import com.aram.legalaid.enums.*;
import com.aram.legalaid.exception.ForbiddenException;
import com.aram.legalaid.exception.ResourceNotFoundException;
import com.aram.legalaid.model.*;
import com.aram.legalaid.repository.AIResultRepository;
import com.aram.legalaid.repository.ComplaintRepository;
import com.aram.legalaid.repository.UserRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.EnumSet;
import java.util.List;
import java.util.Set;

@Service
public class ComplaintService {
    private static final Set<String> SUPPORTED_LANGUAGES = Set.of("TAMIL", "ENGLISH", "HINDI", "TANGLISH");

    private final ComplaintRepository complaintRepository;
    private final AIResultRepository aiResultRepository;
    private final UserService userService;
    private final AIAnalysisService aiAnalysisService;
    private final NotificationService notificationService;
    private final MapperService mapperService;
    private final BlockchainService blockchainService;
    private final AIClientService aiClientService;
    private final ProfileCompletionService profileCompletionService;
    private final EmailService emailService;
    private final UserRepository userRepository;
    private final JobService jobService;
    private final RedisNotificationPublisher redisNotificationPublisher;
    private final CommunicationGateway communicationGateway;
    private final ComplaintPdfService complaintPdfService;
    private final WhatsAppService whatsAppService;
    private final AuditLogService auditLogService;
    private final FallbackAIAnalysisService fallbackAIAnalysisService;
    private final VolunteerActivityService volunteerActivityService;

    @org.springframework.beans.factory.annotation.Value("${app.frontend.url:http://localhost:5173}")
    private String frontendUrl;

    private String resolveTrackUrl() {
        String base = (frontendUrl != null && !frontendUrl.isBlank()) ? frontendUrl.trim() : "http://localhost:5173";
        if (base.endsWith("/")) base = base.substring(0, base.length() - 1);
        return base + "/track-complaint";
    }

    public ComplaintService(ComplaintRepository complaintRepository, AIResultRepository aiResultRepository, UserService userService,
                            AIAnalysisService aiAnalysisService, NotificationService notificationService, MapperService mapperService,
                            BlockchainService blockchainService, AIClientService aiClientService, ProfileCompletionService profileCompletionService,
                            EmailService emailService, UserRepository userRepository, JobService jobService, RedisNotificationPublisher redisNotificationPublisher,
                            CommunicationGateway communicationGateway, ComplaintPdfService complaintPdfService, WhatsAppService whatsAppService,
                            AuditLogService auditLogService, FallbackAIAnalysisService fallbackAIAnalysisService, VolunteerActivityService volunteerActivityService) {
        this.complaintRepository = complaintRepository;
        this.aiResultRepository = aiResultRepository;
        this.userService = userService;
        this.aiAnalysisService = aiAnalysisService;
        this.notificationService = notificationService;
        this.mapperService = mapperService;
        this.blockchainService = blockchainService;
        this.aiClientService = aiClientService;
        this.profileCompletionService = profileCompletionService;
        this.emailService = emailService;
        this.userRepository = userRepository;
        this.jobService = jobService;
        this.redisNotificationPublisher = redisNotificationPublisher;
        this.communicationGateway = communicationGateway;
        this.complaintPdfService = complaintPdfService;
        this.whatsAppService = whatsAppService;
        this.auditLogService = auditLogService;
        this.fallbackAIAnalysisService = fallbackAIAnalysisService;
        this.volunteerActivityService = volunteerActivityService;
    }

    @Transactional
    public ComplaintResponse submit(ComplaintRequest request) {
        User user = userService.currentUser();
        
        // Enforce profile completion gate
        ProfileCompletionService.CompletionState state = profileCompletionService.recalculateAndSave(user);
        if (user.getRole() != Role.CITIZEN) {
            throw new com.aram.legalaid.exception.ForbiddenException("Only Citizens can submit complaints.");
        }
        if (!state.isProfileCompleted()) {
            throw new com.aram.legalaid.exception.ProfileIncompleteException(
                "Please complete and verify your profile before submitting a complaint.",
                state.getCompletionPercentage()
            );
        }

        validateLanguage(request.language());

        Complaint complaint = new Complaint();
        complaint.setUser(user);
        
        // Generate unique complaint ID: ARAM-{YY}-{STATE}-{DISTRICT}-{SEQUENCE}
        int year = java.time.LocalDateTime.now().getYear();
        String stateCode = getStateCode(user.getState());
        String districtCode = getDistrictCode(request.district());
        Long seqVal = complaintRepository.getNextComplaintSequenceValue();
        long val = seqVal != null ? seqVal : 1L;
        String sequenceStr = String.format("%06d", val);
        String customId = String.format("ARAM-%02d-%s-%s-%s", year % 100, stateCode, districtCode, sequenceStr);
        complaint.setComplaintCustomId(customId);

        complaint.setTitle(request.title().trim());
        complaint.setDescription(request.description().trim());
        complaint.setLanguage(request.language().trim().toUpperCase());
        complaint.setDistrict(request.district());
        complaint.setInputMode(request.inputMode());
        complaint.setTranscribedText(request.transcribedText());
        complaint.setTranscriptionConfidence(request.transcriptionConfidence());
        if (request.category() != null) {
            try {
                complaint.setCategory(com.aram.legalaid.enums.ComplaintCategory.valueOf(request.category().toUpperCase()));
            } catch (Exception e) {}
        }
        if (complaint.getCategory() == null) {
            complaint.setCategory(com.aram.legalaid.enums.ComplaintCategory.GENERAL_LEGAL_AID);
        }
        boolean autoWomenSensitive = complaint.getCategory() == ComplaintCategory.WOMEN_SAFETY_DOMESTIC_VIOLENCE
                || (request.category() != null && "WORKPLACE_HARASSMENT".equalsIgnoreCase(request.category().trim()));
        boolean effectiveSensitive = Boolean.TRUE.equals(request.sensitive()) || autoWomenSensitive;
        complaint.setSensitive(effectiveSensitive);
        complaint.setWomenSensitive(autoWomenSensitive || (effectiveSensitive && request.preferredHelperGender() == HelperGender.FEMALE));
        complaint.setPreferredHelperGender(
                request.preferredHelperGender() != null
                        ? request.preferredHelperGender()
                        : (complaint.isWomenSensitive() ? HelperGender.FEMALE : HelperGender.ANY)
        );
        complaint.setIdentityVisibility(
                request.identityVisibility() != null
                        ? request.identityVisibility()
                        : (complaint.isWomenSensitive() ? IdentityVisibility.HIDDEN : IdentityVisibility.VISIBLE)
        );
        complaint.setDisclaimerAccepted(Boolean.TRUE.equals(request.disclaimerAccepted()));
        if (complaint.isDisclaimerAccepted()) {
            complaint.setDisclaimerAcceptedAt(java.time.LocalDateTime.now());
        }
        if (request.safeContactMethod() != null) {
            complaint.setSafeContactMethod(request.safeContactMethod());
        }
        if (request.safeContactTime() != null) {
            complaint.setSafeContactTime(request.safeContactTime());
        }
        if (request.priority() != null) {
            try {
                complaint.setPriority(com.aram.legalaid.enums.PriorityLevel.valueOf(request.priority().toUpperCase()));
            } catch (Exception e) {}
        }
        if (complaint.getPriority() == null) {
            complaint.setPriority(com.aram.legalaid.enums.PriorityLevel.MEDIUM);
        }
        complaint.setStatus(ComplaintStatus.SUBMITTED);

        Complaint savedComplaint = complaintRepository.save(complaint);
        try {
            auditLogService.log("COMPLAINT_FILED", user.getEmail(), "New complaint registered: " + savedComplaint.getComplaintCustomId() + " in district " + savedComplaint.getDistrict());
        } catch (Exception alEx) {
            System.err.println("Audit log error on complaint submit: " + alEx.getMessage());
        }
        Runnable mineTask = () -> {
            try {
                blockchainService.mineBlock(savedComplaint);
            } catch (Exception bex) {
                System.err.println("Async blockchain mine failed: " + bex.getMessage());
            }
        };

        if (org.springframework.transaction.support.TransactionSynchronizationManager.isActualTransactionActive()) {
            org.springframework.transaction.support.TransactionSynchronizationManager.registerSynchronization(
                new org.springframework.transaction.support.TransactionSynchronization() {
                    @Override
                    public void afterCommit() {
                        java.util.concurrent.CompletableFuture.runAsync(mineTask);
                    }
                }
            );
        } else {
            java.util.concurrent.CompletableFuture.runAsync(mineTask);
        }
        
        try {
            communicationGateway.notifyComplaintSubmitted(savedComplaint, user);
        } catch (Exception e) {
            System.err.println("Failed to dispatch communication gateway submission: " + e.getMessage());
        }
        // Notify district and global admins
        try {
            List<User> admins = userService.getAdmins();
            for (User admin : admins) {
                if (admin.getDistrict() == null || admin.getDistrict().equalsIgnoreCase("GLOBAL") || (savedComplaint.getDistrict() != null && admin.getDistrict().equalsIgnoreCase(savedComplaint.getDistrict()))) {
                    notificationService.create(admin, "New complaint registered in " + savedComplaint.getDistrict() + ": " + savedComplaint.getComplaintCustomId() + " (" + savedComplaint.getTitle() + ")", NotificationType.IN_APP);
                }
            }
            userRepository.findByRole(Role.SUPER_ADMIN).forEach(superAdmin -> {
                notificationService.create(superAdmin, "New grievance filed: " + savedComplaint.getComplaintCustomId() + " (" + savedComplaint.getDistrict() + ")", NotificationType.IN_APP);
            });
        } catch (Exception nEx) {
            System.err.println("Admin notification error: " + nEx.getMessage());
        }

        // Redis WebSocket publish for new complaint submission
        redisNotificationPublisher.publishNotification(
                "NEW_COMPLAINT",
                savedComplaint.getId(),
                user.getId(),
                "New complaint submitted: ARAM-" + savedComplaint.getId()
        );

        try {
            String citizenState = (user.getState() != null && !user.getState().trim().isEmpty()) ? user.getState() : "Tamil Nadu";
            emailService.sendComplaintSubmittedEmail(user.getEmail(), user.getName(), savedComplaint.getComplaintCustomId(), savedComplaint.getDistrict(), citizenState);
        } catch (Exception e) {
            System.err.println("Failed to send complaint submission email: " + e.getMessage());
        }

        // Asynchronously queue AI Analysis using the existing Redis queue
        java.util.Map<String, Object> metadata = new java.util.HashMap<>();
        metadata.put("complaintId", savedComplaint.getComplaintCustomId());
        metadata.put("title", savedComplaint.getTitle());
        metadata.put("description", savedComplaint.getDescription());
        metadata.put("languageHint", savedComplaint.getLanguage());
        metadata.put("district", savedComplaint.getDistrict());
        metadata.put("isSensitive", savedComplaint.isSensitive());
        metadata.put("preferredHelperGender", savedComplaint.getPreferredHelperGender() != null ? savedComplaint.getPreferredHelperGender().name() : "ANY");
        metadata.put("userId", user.getId());

        List<Complaint> previous = complaintRepository.findByUserOrderByCreatedAtDesc(user);
        List<java.util.Map<String, Object>> existingPayloads = new java.util.ArrayList<>();
        for (Complaint p : previous) {
            if (!p.getId().equals(savedComplaint.getId())) {
                existingPayloads.add(java.util.Map.of(
                    "id", p.getId(),
                    "title", p.getTitle() != null ? p.getTitle() : "",
                    "description", p.getDescription() != null ? p.getDescription() : ""
                ));
            }
        }
        metadata.put("existingComplaints", existingPayloads);

        String metadataJson = "";
        try {
            metadataJson = new com.fasterxml.jackson.databind.ObjectMapper().writeValueAsString(metadata);
        } catch (Exception ignored) {}

        jobService.createJob(savedComplaint.getId(), user.getId(), "COMPLAINT_ANALYSIS", "complaint_" + savedComplaint.getId(), metadataJson);

        java.util.concurrent.CompletableFuture.runAsync(() -> {
            try {
                aiAnalysisService.analyzeAndSave(savedComplaint);
            } catch (Exception ex) {
                System.err.println("Async AI analysis failed, falling back to local heuristic: " + ex.getMessage());
                try {
                    fallbackAIAnalysisService.analyzeAndSave(savedComplaint);
                } catch (Exception fex) {
                    System.err.println("Fallback AI analysis error: " + fex.getMessage());
                }
            }
        });

        return mapperService.toComplaintResponse(savedComplaint, null);
    }

    public List<ComplaintResponse> myComplaints() {
        User user = userService.currentUser();
        return complaintRepository.findByUserOrderByCreatedAtDesc(user).stream()
                .map(c -> mapperService.toComplaintResponse(c, aiResultRepository.findByComplaint(c).orElse(null)))
                .toList();
    }

    public ComplaintResponse getById(Long id) {
        Complaint complaint = findComplaint(id);
        User user = userService.currentUser();
        
        // Scope permissions
        if (user.getRole() != Role.SUPER_ADMIN && user.getRole() != Role.ADMIN) {
            if (!complaint.getUser().getId().equals(user.getId())
                    && (user.getRole() != Role.HELPER || complaint.getAssignedHelper() == null || !complaint.getAssignedHelper().getId().equals(user.getId()))) {
                throw new ForbiddenException("You cannot view this complaint");
            }
        } else if (user.getRole() == Role.ADMIN && user.getDistrict() != null && !user.getDistrict().equalsIgnoreCase("GLOBAL")) {
            // Scope Admin queries by district
            if (complaint.getDistrict() == null || !complaint.getDistrict().equalsIgnoreCase(user.getDistrict())) {
                throw new ForbiddenException("Access denied: Case does not belong to your district (" + user.getDistrict() + ")");
            }
        }
        return mapperService.toComplaintResponse(complaint, aiResultRepository.findByComplaint(complaint).orElse(null));
    }

    public ComplaintResponse getByCustomId(String customId) {
        Complaint complaint = complaintRepository.findByComplaintCustomId(customId)
                .orElseThrow(() -> new ResourceNotFoundException("Complaint not found with ID: " + customId));
        
        User user = userService.currentUser();
        
        // Scope permissions
        if (user.getRole() != Role.SUPER_ADMIN && user.getRole() != Role.ADMIN) {
            if (!complaint.getUser().getId().equals(user.getId())
                    && (user.getRole() != Role.HELPER || complaint.getAssignedHelper() == null || !complaint.getAssignedHelper().getId().equals(user.getId()))) {
                throw new ForbiddenException("You cannot view this complaint");
            }
        } else if (user.getRole() == Role.ADMIN && user.getDistrict() != null && !user.getDistrict().equalsIgnoreCase("GLOBAL")) {
            // Scope Admin queries by district
            if (complaint.getDistrict() == null || !complaint.getDistrict().equalsIgnoreCase(user.getDistrict())) {
                throw new ForbiddenException("Access denied: Case does not belong to your district (" + user.getDistrict() + ")");
            }
        }
        return mapperService.toComplaintResponse(complaint, aiResultRepository.findByComplaint(complaint).orElse(null));
    }

    @Transactional
    public AIResultResponse reAnalyze(Long id) {
        Complaint complaint = findComplaint(id);
        User user = userService.currentUser();
        
        if (user.getRole() == Role.ADMIN && user.getDistrict() != null && !user.getDistrict().equalsIgnoreCase("GLOBAL")) {
            if (complaint.getDistrict() == null || !complaint.getDistrict().equalsIgnoreCase(user.getDistrict())) {
                throw new ForbiddenException("Access denied: Case does not belong to your district (" + user.getDistrict() + ")");
            }
        } else if (user.getRole() != Role.SUPER_ADMIN && user.getRole() != Role.ADMIN && !complaint.getUser().getId().equals(user.getId())) {
            throw new ForbiddenException("You cannot analyze this complaint");
        }
        
        // Clean up old AIResult
        aiResultRepository.findByComplaint(complaint).ifPresent(aiResultRepository::delete);
        
        // Re-queue analysis job
        java.util.Map<String, Object> metadata = new java.util.HashMap<>();
        metadata.put("complaintId", complaint.getComplaintCustomId());
        metadata.put("title", complaint.getTitle());
        metadata.put("description", complaint.getDescription());
        metadata.put("languageHint", complaint.getLanguage());
        metadata.put("district", complaint.getDistrict());
        metadata.put("isSensitive", complaint.isSensitive());
        metadata.put("preferredHelperGender", complaint.getPreferredHelperGender() != null ? complaint.getPreferredHelperGender().name() : "ANY");
        metadata.put("userId", complaint.getUser().getId());

        List<Complaint> previous = complaintRepository.findByUserOrderByCreatedAtDesc(complaint.getUser());
        List<java.util.Map<String, Object>> existingPayloads = new java.util.ArrayList<>();
        for (Complaint p : previous) {
            if (!p.getId().equals(complaint.getId())) {
                existingPayloads.add(java.util.Map.of(
                    "id", p.getId(),
                    "title", p.getTitle() != null ? p.getTitle() : "",
                    "description", p.getDescription() != null ? p.getDescription() : ""
                ));
            }
        }
        metadata.put("existingComplaints", existingPayloads);

        String metadataJson = "";
        try {
            metadataJson = new com.fasterxml.jackson.databind.ObjectMapper().writeValueAsString(metadata);
        } catch (Exception ignored) {}

        complaint.setStatus(ComplaintStatus.SUBMITTED);
        complaintRepository.save(complaint);

        jobService.createJob(complaint.getId(), complaint.getUser().getId(), "COMPLAINT_ANALYSIS", "complaint_" + complaint.getId(), metadataJson);
        
        return null;
    }

    @Transactional
    public ComplaintResponse updateStatus(Long id, StatusUpdateRequest request) {
        Complaint complaint = findComplaint(id);
        User user = userService.currentUser();
        if (user.getRole() != Role.ADMIN && user.getRole() != Role.SUPER_ADMIN && user.getRole() != Role.HELPER) {
            throw new ForbiddenException("Only assigned Legal Guide or Administrator can update complaint status");
        }

        // Admin scoping
        if (user.getRole() == Role.ADMIN && user.getDistrict() != null && !user.getDistrict().equalsIgnoreCase("GLOBAL")) {
            if (complaint.getDistrict() == null || !complaint.getDistrict().equalsIgnoreCase(user.getDistrict())) {
                throw new ForbiddenException("Access denied: Case does not belong to your district (" + user.getDistrict() + ")");
            }
        }
        
        // Guide scoping
        if (user.getRole() == Role.HELPER) {
            if (complaint.getAssignedHelper() == null || !complaint.getAssignedHelper().getId().equals(user.getId())) {
                throw new ForbiddenException("Only the assigned Guide can update this complaint status");
            }
        }
        
        // Enforce state transitions
        validateTransition(complaint.getStatus(), request.status(), user.getRole());
        ComplaintStatus oldStatus = complaint.getStatus();
        complaint.setStatus(request.status());
        if (request.note() != null) {
            complaint.setLegalOpinion(request.note());
        }
        Complaint saved = complaintRepository.save(complaint);
        
        try {
            aiClientService.syncComplaint(
                saved.getComplaintCustomId(),
                saved.getStatus().name(),
                saved.getAssignedHelper() != null ? saved.getAssignedHelper().getId().toString() : null,
                saved.getAssignedHelper() != null ? saved.getAssignedHelper().getName() : null,
                request.note()
            );
        } catch (Exception e) {
            System.err.println("FastAPI sync failed: " + e.getMessage());
        }

        if (saved.getUser() != null && oldStatus != request.status()) {
            try {
                communicationGateway.notifyStatusUpdated(
                    saved,
                    saved.getUser(),
                    oldStatus,
                    request.status(),
                    request.note()
                );
                if (request.status() == ComplaintStatus.RESOLVED || request.status() == ComplaintStatus.RESOLVED_BY_GUIDE) {
                    emailService.sendCaseResolvedEmail(
                        saved.getUser().getEmail(),
                        saved.getUser().getName(),
                        saved.getComplaintCustomId(),
                        request.note()
                    );
                }
            } catch (Exception cgEx) {
                System.err.println("Communication gateway status update error: " + cgEx.getMessage());
            }
        }

        if (user.getRole() == Role.HELPER) {
            try {
                volunteerActivityService.logActivity(
                    user.getId(),
                    request.status() == ComplaintStatus.RESOLVED || request.status() == ComplaintStatus.RESOLVED_BY_GUIDE ? "COMPLAINT_RESOLVED" : "STATUS_UPDATED",
                    "Updated status of " + saved.getComplaintCustomId() + " to " + request.status(),
                    "COMPLAINT",
                    String.valueOf(saved.getId()),
                    "/volunteer/cases",
                    null,
                    "{\"status\":\"" + request.status() + "\"}"
                );
            } catch (Exception vEx) {
                System.err.println("Volunteer activity log error: " + vEx.getMessage());
            }
        }

        return mapperService.toComplaintResponse(saved, aiResultRepository.findByComplaint(saved).orElse(null));
    }

    void validateTransition(ComplaintStatus current, ComplaintStatus next, Role actorRole) {
        if (current == next) return;

        if (current == ComplaintStatus.DELETED || current == ComplaintStatus.REJECTED) {
            throw new com.aram.legalaid.exception.BadRequestException("Terminated cases (deleted/rejected) cannot be updated.");
        }

        if (current == ComplaintStatus.CLOSED || current == ComplaintStatus.CLOSED_BY_USER) {
            if (next != ComplaintStatus.REOPEN_REQUESTED) {
                throw new com.aram.legalaid.exception.BadRequestException("A closed case cannot be directly updated. Please request to reopen first.");
            }
            return;
        }

        if (next == ComplaintStatus.REJECTED || next == ComplaintStatus.CLOSED || next == ComplaintStatus.DELETED) {
            if (actorRole != Role.ADMIN && actorRole != Role.SUPER_ADMIN) {
                throw new ForbiddenException("Only Administrators can reject, close, or delete a case.");
            }
        }

        Set<ComplaintStatus> allowed = switch (current) {
            case DRAFT -> EnumSet.of(ComplaintStatus.SUBMITTED, ComplaintStatus.DELETED);
            case SUBMITTED, AI_ANALYZED, AI_ANALYSIS, EMERGENCY, HUMAN_REVIEW_REQUIRED -> EnumSet.of(
                    ComplaintStatus.AI_ANALYZED, ComplaintStatus.AI_ANALYSIS,
                    ComplaintStatus.DOCUMENTS_PENDING, ComplaintStatus.EVIDENCE_REQUIRED,
                    ComplaintStatus.AUTHORITY_RECOMMENDED, ComplaintStatus.CITIZEN_ACTION_PENDING,
                    ComplaintStatus.UNDER_REVIEW, ComplaintStatus.ASSIGNMENT_PENDING,
                    ComplaintStatus.HELPER_ASSIGNED, ComplaintStatus.GUIDE_ASSIGNED,
                    ComplaintStatus.HUMAN_REVIEW_REQUIRED, ComplaintStatus.ESCALATED,
                    ComplaintStatus.REJECTED
            );
            case DOCUMENTS_PENDING, EVIDENCE_REQUIRED, AUTHORITY_RECOMMENDED, CITIZEN_ACTION_PENDING,
                 UNDER_REVIEW, ASSIGNMENT_PENDING -> EnumSet.of(
                    ComplaintStatus.DOCUMENTS_PENDING, ComplaintStatus.EVIDENCE_REQUIRED,
                    ComplaintStatus.AUTHORITY_RECOMMENDED, ComplaintStatus.CITIZEN_ACTION_PENDING,
                    ComplaintStatus.UNDER_REVIEW, ComplaintStatus.ASSIGNMENT_PENDING,
                    ComplaintStatus.HELPER_ASSIGNED, ComplaintStatus.GUIDE_ASSIGNED,
                    ComplaintStatus.GUIDE_REVIEWING, ComplaintStatus.IN_PROGRESS,
                    ComplaintStatus.EVIDENCE_REVIEW, ComplaintStatus.WAITING_FOR_CITIZEN,
                    ComplaintStatus.ESCALATED, ComplaintStatus.REJECTED
            );
            case HELPER_ASSIGNED, GUIDE_ASSIGNED, GUIDE_REVIEWING, WAITING_FOR_CITIZEN,
                 EVIDENCE_REVIEW, ACTION_RECOMMENDED, REFERRED_TO_AUTHORITY, IN_PROGRESS, ESCALATED -> EnumSet.of(
                    ComplaintStatus.GUIDE_REVIEWING, ComplaintStatus.WAITING_FOR_CITIZEN,
                    ComplaintStatus.EVIDENCE_REVIEW, ComplaintStatus.ACTION_RECOMMENDED,
                    ComplaintStatus.REFERRED_TO_AUTHORITY, ComplaintStatus.IN_PROGRESS,
                    ComplaintStatus.ESCALATED, ComplaintStatus.RESOLVED_BY_GUIDE,
                    ComplaintStatus.RESOLVED, ComplaintStatus.REJECTED
            );
            case RESOLVED_BY_GUIDE -> EnumSet.of(
                    ComplaintStatus.RESOLVED, ComplaintStatus.CLOSED,
                    ComplaintStatus.CLOSED_BY_USER, ComplaintStatus.REOPEN_REQUESTED,
                    ComplaintStatus.IN_PROGRESS
            );
            case RESOLVED -> EnumSet.of(
                    ComplaintStatus.CLOSED, ComplaintStatus.CLOSED_BY_USER,
                    ComplaintStatus.REOPEN_REQUESTED
            );
            case REOPEN_REQUESTED -> EnumSet.of(
                    ComplaintStatus.UNDER_REVIEW, ComplaintStatus.IN_PROGRESS,
                    ComplaintStatus.HELPER_ASSIGNED, ComplaintStatus.REJECTED
            );
            default -> EnumSet.noneOf(ComplaintStatus.class);
        };

        if (!allowed.contains(next)) {
            throw new com.aram.legalaid.exception.BadRequestException(
                    "Invalid status transition from " + current + " to " + next + ". Case must progress through review/assignment stages before resolution."
            );
        }
    }

    public Complaint findComplaint(Long id) {
        return complaintRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Complaint not found with id: " + id));
    }

    public List<ComplaintResponse> allComplaints() {
        User currentUser = userService.currentUser();
        List<Complaint> list;
        if (currentUser.getRole() == Role.SUPER_ADMIN || currentUser.getDistrict() == null || currentUser.getDistrict().equalsIgnoreCase("GLOBAL")) {
            list = complaintRepository.findAllByOrderByCreatedAtDesc();
        } else {
            list = complaintRepository.findByDistrictOrderByCreatedAtDesc(currentUser.getDistrict());
        }
        return list.stream()
                .map(c -> mapperService.toComplaintResponse(c, aiResultRepository.findByComplaint(c).orElse(null)))
                .toList();
    }

    @Transactional(readOnly = true)
    public java.util.Map<String, Object> emailCopy(Long id) {
        Complaint complaint = findComplaint(id);
        User currentUser = userService.currentUser();
        
        if (!currentUser.getId().equals(complaint.getUser().getId()) && currentUser.getRole() != Role.ADMIN && currentUser.getRole() != Role.SUPER_ADMIN) {
            throw new ForbiddenException("You can only email copies of your own complaints.");
        }
        
        String recipientEmail = currentUser.getEmail();
        String customId = complaint.getComplaintCustomId() != null ? complaint.getComplaintCustomId() : ("CMP-" + complaint.getId());
        emailService.sendComplaintSubmittedEmail(
            recipientEmail,
            currentUser.getName(),
            customId,
            complaint.getDistrict() != null ? complaint.getDistrict() : "Tamil Nadu",
            (complaint.getUser() != null && complaint.getUser().getState() != null) ? complaint.getUser().getState() : "Tamil Nadu"
        );
        
        return java.util.Map.of(
            "success", true,
            "message", "Complaint copy sent to " + recipientEmail,
            "email", recipientEmail
        );
    }

    @Transactional(readOnly = true)
    public byte[] generateStatusPdf(Long id) {
        Complaint complaint = findComplaint(id);
        User currentUser = userService.currentUser();
        
        if (!currentUser.getId().equals(complaint.getUser().getId()) 
                && currentUser.getRole() != Role.ADMIN 
                && currentUser.getRole() != Role.SUPER_ADMIN
                && (currentUser.getRole() != Role.HELPER || complaint.getAssignedHelper() == null || !complaint.getAssignedHelper().getId().equals(currentUser.getId()))) {
            throw new ForbiddenException("You can only download status PDFs for your own cases.");
        }
        return complaintPdfService.generateComplaintStatusPdf(complaint, complaint.getUser());
    }

    @Transactional(readOnly = true)
    public java.util.Map<String, Object> sendWhatsappPdf(Long id) {
        Complaint complaint = findComplaint(id);
        User currentUser = userService.currentUser();

        if (!currentUser.getId().equals(complaint.getUser().getId()) 
                && currentUser.getRole() != Role.ADMIN 
                && currentUser.getRole() != Role.SUPER_ADMIN) {
            throw new ForbiddenException("You can only request WhatsApp status reports for your own cases.");
        }

        User citizen = complaint.getUser();
        if (citizen.getMobile() == null || citizen.getMobile().trim().isEmpty()) {
            throw new com.aram.legalaid.exception.BadRequestException("No registered mobile number found for this account. Please update your profile with a valid mobile number.");
        }

        byte[] pdfBytes = complaintPdfService.generateComplaintStatusPdf(complaint, citizen);
        String caseId = (complaint.getComplaintCustomId() != null && !complaint.getComplaintCustomId().isBlank())
                ? complaint.getComplaintCustomId()
                : "ARAM-2026-" + String.format("%06d", complaint.getId());
        String filename = "ARAM_" + caseId.replace("-", "_") + "_Status.pdf";
        String caption = "📄 ARAM Civic Legal Aid — Official Status Report for Case " + caseId;

        boolean dispatched = whatsAppService.sendDocumentMessage(citizen.getMobile(), pdfBytes, filename, caption);

        // Also send a friendly confirmation text
        String confirmMsg = String.format(
                "📋 *ARAM Case Status Document Sent*\n\n" +
                "Vanakkam %s,\n" +
                "Your requested official case report for *%s* has been delivered above.\n" +
                "Current Status: *%s*\n\n" +
                "For live updates, visit: %s",
                citizen.getName(), caseId,
                complaint.getStatus() != null ? complaint.getStatus().name().replace("_", " ") : "SUBMITTED",
                resolveTrackUrl()
        );
        whatsAppService.sendTextMessage(citizen.getMobile(), confirmMsg);

        java.util.Map<String, Object> res = new java.util.HashMap<>();
        res.put("success", dispatched);
        res.put("caseId", caseId);
        res.put("mobile", citizen.getMobile());
        res.put("isSandbox", whatsAppService.isSandboxMode());
        res.put("message", whatsAppService.isSandboxMode()
                ? "Status PDF generated and logged to WhatsApp sandbox outbox (Target: +91" + citizen.getMobile() + ")"
                : "Official Status PDF successfully sent to your registered WhatsApp number (+91 " + citizen.getMobile() + ")");
        return res;
    }

    private void validateLanguage(String language) {
        if (language == null || !SUPPORTED_LANGUAGES.contains(language.trim().toUpperCase())) {
            throw new com.aram.legalaid.exception.BadRequestException("Supported languages: TAMIL, ENGLISH, HINDI, TANGLISH");
        }
    }

    public java.util.Map<String, Object> checkSimilarity(String title, String description) {
        User user = userService.currentUser();
        List<Complaint> previous = complaintRepository.findByUserOrderByCreatedAtDesc(user);
        
        if (previous.isEmpty()) {
            return java.util.Map.of("similarComplaintFound", false, "similarityScore", 0.0);
        }
        
        List<java.util.Map<String, Object>> existingPayloads = new java.util.ArrayList<>();
        for (Complaint p : previous) {
            existingPayloads.add(java.util.Map.of(
                "id", p.getId(),
                "title", p.getTitle() != null ? p.getTitle() : "",
                "description", p.getDescription() != null ? p.getDescription() : ""
            ));
        }
        
        AiTriageResponse triageRes = aiClientService.analyzeComplaint(
            "", null, "Coimbatore", title, description, "en", "Coimbatore", false, "ANY", existingPayloads
        );
        
        Long similarId = null;
        if (triageRes.similarComplaintFound()) {
            for (Complaint p : previous) {
                if (p.getStatus() != ComplaintStatus.RESOLVED) {
                    similarId = p.getId();
                    break;
                }
            }
            if (similarId == null && !previous.isEmpty()) {
                similarId = previous.get(0).getId();
            }
        }
        
        return java.util.Map.of(
            "similarComplaintFound", triageRes.similarComplaintFound(),
            "similarComplaintId", similarId != null ? similarId : 0L,
            "similarityScore", triageRes.similarComplaintFound() ? 0.85 : 0.0
        );
    }

    private static String getStateCode(String stateName) {
        if (stateName == null || stateName.trim().isEmpty()) {
            return "TN";
        }
        String normalized = stateName.trim().toUpperCase();
        if (normalized.equals("TAMIL NADU") || normalized.equals("TAMILNADU")) {
            return "TN";
        }
        if (normalized.equals("PUDUCHERRY") || normalized.equals("PONDICHERRY")) {
            return "PY";
        }
        if (normalized.equals("KERALA")) {
            return "KL";
        }
        if (normalized.equals("KARNATAKA")) {
            return "KA";
        }
        if (normalized.equals("ANDHRA PRADESH")) {
            return "AP";
        }
        if (normalized.length() >= 2) {
            return normalized.substring(0, 2);
        }
        return "TN";
    }

    private static String getDistrictCode(String districtName) {
        if (districtName == null || districtName.trim().isEmpty()) {
            return "CBE";
        }
        String normalized = districtName.trim().toLowerCase();
        switch (normalized) {
            case "chennai": return "CHE";
            case "coimbatore": return "CBE";
            case "madurai": return "MDU";
            case "tiruchirappalli":
            case "trichy": return "TRZ";
            case "salem": return "SLM";
            case "tirunelveli": return "TNV";
            case "erode": return "ERD";
            case "vellore": return "VLR";
            case "thoothukudi":
            case "tuticorin": return "TUT";
            case "nagercoil": return "NGL";
            default:
                if (normalized.length() >= 3) {
                    return normalized.substring(0, 3).toUpperCase();
                }
                return "CBE";
        }
    }
}
