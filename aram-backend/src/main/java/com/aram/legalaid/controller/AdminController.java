package com.aram.legalaid.controller;

import com.aram.legalaid.dto.*;
import com.aram.legalaid.enums.ComplaintStatus;
import com.aram.legalaid.enums.Role;
import com.aram.legalaid.enums.UserStatus;
import com.aram.legalaid.model.AuditLog;
import com.aram.legalaid.model.User;
import com.aram.legalaid.model.Complaint;
import com.aram.legalaid.model.AIResult;
import com.aram.legalaid.model.LegalGuidePerformanceProfile;
import com.aram.legalaid.repository.AuditLogRepository;
import com.aram.legalaid.repository.ComplaintRepository;
import com.aram.legalaid.repository.UserRepository;
import com.aram.legalaid.service.AdminService;
import com.aram.legalaid.service.AuditLogService;
import com.aram.legalaid.service.ComplaintService;
import com.aram.legalaid.service.MapperService;
import com.aram.legalaid.service.VolunteerActivityService;
import com.aram.legalaid.service.UserService;
import java.util.Optional;
import com.aram.legalaid.util.ExcelExportUtil;
import jakarta.validation.Valid;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.io.IOException;
import java.security.Principal;
import java.util.List;
import java.util.Map;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.crypto.password.PasswordEncoder;

import com.aram.legalaid.repository.GuideInvitationRepository;
import com.aram.legalaid.model.GuideInvitation;
import java.time.LocalDateTime;
import java.util.UUID;

@RestController
@RequestMapping("/api/admin")
public class AdminController {
    private final AdminService adminService;
    private final ComplaintService complaintService;
    private final UserRepository userRepository;
    private final ComplaintRepository complaintRepository;
    private final MapperService mapperService;
    private final AuditLogService auditLogService;
    private final AuditLogRepository auditLogRepository;
    private final PasswordEncoder passwordEncoder;
    private final GuideInvitationRepository guideInvitationRepository;
    private final UserService userService;
    private final com.aram.legalaid.service.AIClientService aiClientService;
    private final VolunteerActivityService volunteerActivityService;
    private final com.aram.legalaid.repository.AiCorrectionLogRepository aiCorrectionLogRepository;
    private final com.aram.legalaid.repository.AIResultRepository aiResultRepository;
    private final com.aram.legalaid.repository.LegalGuideProfileRepository guideProfileRepository;
    private final com.aram.legalaid.repository.LegalGuidePerformanceProfileRepository performanceProfileRepository;
    private final com.aram.legalaid.service.LegalGuideLevelService levelService;
    private final com.aram.legalaid.repository.GuideAssignmentDecisionLogRepository guideAssignmentDecisionLogRepository;
    private final com.aram.legalaid.service.EmailService emailService;

    @Autowired
    private com.aram.legalaid.service.BlockchainService blockchainService;

    @Autowired
    private com.aram.legalaid.repository.BlockchainBlockRepository blockchainBlockRepository;

    @Autowired
    private com.aram.legalaid.scheduler.AuditMonitoringScheduler auditMonitoringScheduler;

    @Autowired
    private com.aram.legalaid.service.StatewideAnalyticsService statewideAnalyticsService;

    @Autowired
    private com.aram.legalaid.service.CommunicationGateway communicationGateway;

    @Autowired
    private com.aram.legalaid.service.CaseDispatchService caseDispatchService;

    @Value("${app.frontend.url:http://localhost:5173}")
    private String frontendUrl;

    public AdminController(AdminService adminService, ComplaintService complaintService, UserRepository userRepository,
                           ComplaintRepository complaintRepository, MapperService mapperService,
                           AuditLogService auditLogService, AuditLogRepository auditLogRepository,
                           PasswordEncoder passwordEncoder, GuideInvitationRepository guideInvitationRepository,
                           UserService userService,
                           com.aram.legalaid.service.AIClientService aiClientService,
                           VolunteerActivityService volunteerActivityService,
                           com.aram.legalaid.repository.AiCorrectionLogRepository aiCorrectionLogRepository,
                           com.aram.legalaid.repository.AIResultRepository aiResultRepository,
                           com.aram.legalaid.repository.LegalGuideProfileRepository guideProfileRepository,
                           com.aram.legalaid.repository.LegalGuidePerformanceProfileRepository performanceProfileRepository,
                           com.aram.legalaid.service.LegalGuideLevelService levelService,
                           com.aram.legalaid.repository.GuideAssignmentDecisionLogRepository guideAssignmentDecisionLogRepository,
                           com.aram.legalaid.service.EmailService emailService) {
        this.adminService = adminService;
        this.complaintService = complaintService;
        this.userRepository = userRepository;
        this.complaintRepository = complaintRepository;
        this.mapperService = mapperService;
        this.auditLogService = auditLogService;
        this.auditLogRepository = auditLogRepository;
        this.passwordEncoder = passwordEncoder;
        this.guideInvitationRepository = guideInvitationRepository;
        this.userService = userService;
        this.aiClientService = aiClientService;
        this.volunteerActivityService = volunteerActivityService;
        this.aiCorrectionLogRepository = aiCorrectionLogRepository;
        this.aiResultRepository = aiResultRepository;
        this.guideProfileRepository = guideProfileRepository;
        this.performanceProfileRepository = performanceProfileRepository;
        this.levelService = levelService;
        this.guideAssignmentDecisionLogRepository = guideAssignmentDecisionLogRepository;
        this.emailService = emailService;
    }

    private User requireCurrentUser(Principal principal) {
        if (principal == null || principal.getName() == null) {
            throw new com.aram.legalaid.exception.ForbiddenException("Authentication required");
        }
        return userRepository.findByEmail(principal.getName())
                .orElseThrow(() -> new com.aram.legalaid.exception.ForbiddenException("Authenticated admin not found"));
    }

    private boolean isSuperAdminUser(User user) {
        return user != null && user.getRole() == Role.SUPER_ADMIN;
    }

    private void enforceDistrictScope(User admin, String targetDistrict) {
        if (isSuperAdminUser(admin)) return;
        if (admin.getDistrict() == null || admin.getDistrict().isBlank() || targetDistrict == null || !admin.getDistrict().equalsIgnoreCase(targetDistrict.trim())) {
            throw new com.aram.legalaid.exception.ForbiddenException("Access Denied: Cross-district access is forbidden (" + admin.getDistrict() + ")");
        }
    }

    @GetMapping("/dashboard")
    public ResponseEntity<AdminDashboardResponse> dashboard(Principal principal) {
        User admin = requireCurrentUser(principal);
        String districtFilter = isSuperAdminUser(admin) ? null : admin.getDistrict();
        return ResponseEntity.ok(adminService.dashboard(districtFilter));
    }

    @GetMapping("/complaints")
    public ResponseEntity<List<ComplaintResponse>> allComplaints(Principal principal) {
        User admin = requireCurrentUser(principal);
        if (isSuperAdminUser(admin)) {
            return ResponseEntity.ok(complaintService.allComplaints());
        }
        return ResponseEntity.ok(complaintService.allComplaints().stream()
                .filter(c -> c.district() != null && c.district().equalsIgnoreCase(admin.getDistrict()))
                .toList());
    }


    @RequestMapping(value = "/complaints/{id}/status", method = {RequestMethod.PUT, RequestMethod.PATCH, RequestMethod.POST})
    public ResponseEntity<ComplaintResponse> updateStatus(@PathVariable Long id, @Valid @RequestBody StatusUpdateRequest request, Principal principal) {
        if (principal != null) {
            User admin = userRepository.findByEmail(principal.getName()).orElse(null);
            if (admin != null && admin.getRole() == Role.ADMIN) {
                if (admin.getDistrict() != null && !admin.getDistrict().isEmpty() && !"GLOBAL".equalsIgnoreCase(admin.getDistrict())) {
                    Complaint complaint = complaintRepository.findById(id)
                            .orElseThrow(() -> new com.aram.legalaid.exception.ResourceNotFoundException("Complaint not found"));
                    if (complaint.getDistrict() != null && !admin.getDistrict().equalsIgnoreCase(complaint.getDistrict())) {
                        throw new com.aram.legalaid.exception.ForbiddenException("Access Denied: You cannot modify complaints outside your assigned district (" + admin.getDistrict() + ")");
                    }
                }
            }
        }
        ComplaintResponse response = complaintService.updateStatus(id, request);
        String adminName = principal != null ? principal.getName() : "admin@gmail.com";
        auditLogService.log("COMPLAINT_STATUS_UPDATED", adminName, "Updated status of complaint ID " + id + " to " + request.status());
        return ResponseEntity.ok(response);
    }

    @GetMapping("/users")
    public ResponseEntity<List<UserResponse>> users(Principal principal) {
        User admin = requireCurrentUser(principal);
        List<User> list = isSuperAdminUser(admin)
                ? userRepository.findAll()
                : userRepository.findAll().stream()
                        .filter(u -> u.getDistrict() != null && u.getDistrict().equalsIgnoreCase(admin.getDistrict()) && u.getRole() != Role.SUPER_ADMIN)
                        .toList();
        return ResponseEntity.ok(list.stream().map(mapperService::toUserResponse).toList());
    }

    @GetMapping("/users/{id}")
    public ResponseEntity<UserResponse> user(@PathVariable Long id, Principal principal) {
        User admin = requireCurrentUser(principal);
        User user = userRepository.findById(id).orElseThrow(() -> new com.aram.legalaid.exception.ResourceNotFoundException("User not found"));
        if (!isSuperAdminUser(admin)) {
            if (user.getRole() == Role.SUPER_ADMIN) {
                throw new com.aram.legalaid.exception.ForbiddenException("Access Denied");
            }
            enforceDistrictScope(admin, user.getDistrict());
        }
        return ResponseEntity.ok(mapperService.toUserResponse(user));
    }

    @PutMapping("/users/{id}")
    public ResponseEntity<UserResponse> updateUser(@PathVariable Long id, @Valid @RequestBody UserUpdateRequest request, Principal principal) {
        User admin = requireCurrentUser(principal);
        User user = userRepository.findById(id).orElseThrow(() -> new com.aram.legalaid.exception.ResourceNotFoundException("User not found"));
        if (!isSuperAdminUser(admin)) {
            if (user.getRole() == Role.SUPER_ADMIN || user.getRole() == Role.ADMIN) {
                throw new com.aram.legalaid.exception.ForbiddenException("Regional Admins cannot modify Admin or Super Admin accounts");
            }
            enforceDistrictScope(admin, user.getDistrict());
        }
        StringBuilder details = new StringBuilder("Updated fields: ");
        if (request.name() != null) { user.setName(request.name()); details.append("name "); }
        if (request.bio() != null) { user.setBio(request.bio()); details.append("bio "); }
        if (request.district() != null && isSuperAdminUser(admin)) { user.setDistrict(request.district()); details.append("district "); }
        if (request.address() != null) { user.setAddress(request.address()); details.append("address "); }
        if (request.preferredLanguage() != null) { user.setPreferredLanguage(request.preferredLanguage()); details.append("preferredLanguage "); }
        if (request.gender() != null) { user.setGender(request.gender()); details.append("gender "); }
        if (request.specialization() != null) { user.setSpecialization(request.specialization()); details.append("specialization "); }
        if (request.mobile() != null) {
            String trimmedMobile = request.mobile().trim();
            if (!trimmedMobile.isEmpty() && !trimmedMobile.equals(user.getMobile())) {
                java.util.Optional<User> existingUserOpt = userRepository.findByMobile(trimmedMobile);
                if (existingUserOpt.isPresent() && !existingUserOpt.get().getId().equals(user.getId())) {
                    throw new com.aram.legalaid.exception.BadRequestException("MOBILE_ALREADY_EXISTS:Mobile number " + trimmedMobile + " is already linked to another account.");
                }
                user.setMobile(trimmedMobile);
                details.append("mobile ");
            }
        }
        if (request.status() != null) {
            user.setStatus(request.status());
            if (request.status() != UserStatus.ACTIVE) {
                user.setTokenVersion(user.getTokenVersion() + 1);
            }
            details.append("status=").append(request.status()).append(" ");
        }
        
        User saved = userRepository.save(user);
        auditLogService.log("USER_UPDATED", admin.getEmail(), "Updated details for user: " + user.getEmail() + ". " + details.toString());
        return ResponseEntity.ok(mapperService.toUserResponse(saved));
    }

    @DeleteMapping("/users/{id}")
    public ResponseEntity<UserResponse> deleteUser(@PathVariable Long id, Principal principal) {
        User admin = requireCurrentUser(principal);
        User user = userRepository.findById(id).orElseThrow(() -> new com.aram.legalaid.exception.ResourceNotFoundException("User not found"));
        if (!isSuperAdminUser(admin)) {
            if (user.getRole() == Role.SUPER_ADMIN || user.getRole() == Role.ADMIN) {
                throw new com.aram.legalaid.exception.ForbiddenException("Regional Admins cannot delete Admin or Super Admin accounts");
            }
            enforceDistrictScope(admin, user.getDistrict());
        }
        user.setStatus(UserStatus.DELETED);
        user.setTokenVersion(user.getTokenVersion() + 1);
        User saved = userRepository.save(user);
        if (user.getRole() == Role.HELPER) {
            caseDispatchService.releaseOpenCasesForDisabledGuide(saved, admin.getEmail());
        }
        auditLogService.log("USER_DELETED", admin.getEmail(), "Soft deleted user: " + user.getEmail());
        return ResponseEntity.ok(mapperService.toUserResponse(saved));
    }

    @GetMapping({"/helpers", "/volunteers"})
    public ResponseEntity<List<UserResponse>> helpers(Principal principal) {
        User admin = requireCurrentUser(principal);
        String districtFilter = isSuperAdminUser(admin) ? null : admin.getDistrict();
        
        List<User> helpers = (districtFilter != null)
                ? userRepository.findByRoleAndDistrict(Role.HELPER, districtFilter)
                : userRepository.findByRole(Role.HELPER);
                
        return ResponseEntity.ok(helpers.stream().map(mapperService::toUserResponse).toList());
    }

    @PutMapping("/helpers/{id}/verify")
    public ResponseEntity<UserResponse> verifyHelper(@PathVariable Long id, Principal principal) {
        User admin = requireCurrentUser(principal);
        User helper = userRepository.findById(id).orElseThrow(() -> new com.aram.legalaid.exception.ResourceNotFoundException("Helper not found"));
        enforceDistrictScope(admin, helper.getDistrict());
        helper.setHelperVerified(true);
        helper.setStatus(UserStatus.ACTIVE);
        User saved = userRepository.save(helper);
        auditLogService.log("HELPER_VERIFIED", admin.getEmail(), "Verified helper: " + helper.getEmail());
        return ResponseEntity.ok(mapperService.toUserResponse(saved));
    }

    @PutMapping("/helpers/{id}/reject")
    public ResponseEntity<UserResponse> rejectHelper(@PathVariable Long id, Principal principal) {
        User admin = requireCurrentUser(principal);
        User helper = userRepository.findById(id).orElseThrow(() -> new com.aram.legalaid.exception.ResourceNotFoundException("Helper not found"));
        enforceDistrictScope(admin, helper.getDistrict());
        helper.setHelperVerified(false);
        helper.setStatus(UserStatus.SUSPENDED);
        helper.setTokenVersion(helper.getTokenVersion() + 1);
        User saved = userRepository.save(helper);
        auditLogService.log("HELPER_REJECTED", admin.getEmail(), "Rejected helper: " + helper.getEmail());
        return ResponseEntity.ok(mapperService.toUserResponse(saved));
    }

    @PutMapping("/complaints/{id}/assign-helper")
    public ResponseEntity<ComplaintResponse> assignHelper(@PathVariable Long id, @RequestBody java.util.Map<String, Object> body, Principal principal) {
        User actor = requireCurrentUser(principal);
        if (body == null || body.get("helperId") == null) {
            throw new com.aram.legalaid.exception.BadRequestException("helperId is required.");
        }
        Long helperId = ((Number) body.get("helperId")).longValue();
        Complaint saved = caseDispatchService.assignCaseToHelper(id, helperId, actor);
        User helper = saved.getAssignedHelper();
        String adminName = actor.getEmail();

        try {
            volunteerActivityService.logActivity(
                helper.getId(),
                "CASE_ASSIGNED",
                "Assigned to complaint " + (saved.getComplaintCustomId() != null ? saved.getComplaintCustomId() : String.valueOf(saved.getId())),
                "COMPLAINT",
                String.valueOf(saved.getId()),
                "/volunteer/cases",
                null,
                "{\"district\":\"" + saved.getDistrict() + "\"}"
            );
        } catch (Exception vEx) {
            System.err.println("Volunteer activity log error: " + vEx.getMessage());
        }

        // Record GuideAssignmentDecisionLog
        try {
            com.aram.legalaid.model.GuideAssignmentDecisionLog decisionLog = new com.aram.legalaid.model.GuideAssignmentDecisionLog();
            decisionLog.setComplaintId(id);
            decisionLog.setAssignedGuideId(helper.getId());
            if (principal != null) {
                userRepository.findByEmail(principal.getName()).ifPresent(admin -> decisionLog.setAdminId(admin.getId()));
            }
            if (body.containsKey("recommendedGuideId") && body.get("recommendedGuideId") != null) {
                decisionLog.setRecommendedGuideId(((Number) body.get("recommendedGuideId")).longValue());
            }
            if (body.containsKey("recommendationScore") && body.get("recommendationScore") != null) {
                decisionLog.setRecommendationScore(((Number) body.get("recommendationScore")).doubleValue());
            }
            if (body.containsKey("modelVersion") && body.get("modelVersion") != null) {
                decisionLog.setModelVersion(String.valueOf(body.get("modelVersion")));
            }
            if (body.containsKey("overrideReason") && body.get("overrideReason") != null) {
                decisionLog.setOverrideReason(String.valueOf(body.get("overrideReason")));
            }
            guideAssignmentDecisionLogRepository.save(decisionLog);
        } catch (Exception e) {
            // log fallback warning but do not break transaction
        }

        try {
            aiClientService.syncComplaint(
                saved.getComplaintCustomId(),
                saved.getStatus().name(),
                helper.getId().toString(),
                helper.getName(),
                "Guide assigned by administrator."
            );
        } catch (Exception e) {
            System.err.println("FastAPI sync failed: " + e.getMessage());
        }

        // Email notifications
        if (saved.getUser() != null && saved.getUser().getEmail() != null) {
            try {
                emailService.sendGuideAssignedEmail(
                    saved.getUser().getEmail(),
                    saved.getUser().getName(),
                    saved.getComplaintCustomId(),
                    helper.getName()
                );
            } catch (Exception e) {
                System.err.println("Failed to send guide assignment email to citizen: " + e.getMessage());
            }
        }

        try {
            communicationGateway.notifyGuideAssigned(saved, saved.getUser(), helper);
        } catch (Exception e) {
            System.err.println("Communication gateway guide assignment dispatch error: " + e.getMessage());
        }
        if (helper.getEmail() != null) {
            try {
                emailService.sendGuideNewCaseEmail(
                    helper.getEmail(),
                    helper.getName(),
                    saved.getComplaintCustomId(),
                    saved.getCategory() != null ? saved.getCategory().name() : "GENERAL",
                    saved.getDistrict(),
                    saved.getLanguage() != null ? saved.getLanguage() : "ENGLISH"
                );
            } catch (Exception e) {
                System.err.println("Failed to send new case email to guide: " + e.getMessage());
            }
        }

        return ResponseEntity.ok(mapperService.toComplaintResponse(saved, null));
    }

    @DeleteMapping("/complaints/{id}")
    public ResponseEntity<ComplaintResponse> deleteComplaint(@PathVariable Long id, Principal principal) {
        Complaint complaint = complaintRepository.findById(id).orElseThrow(() -> new com.aram.legalaid.exception.ResourceNotFoundException("Complaint not found"));
        complaint.setStatus(ComplaintStatus.DELETED);
        Complaint saved = complaintRepository.save(complaint);
        String adminName = principal != null ? principal.getName() : "admin@gmail.com";
        auditLogService.log("COMPLAINT_DELETED", adminName, "Soft deleted complaint ID " + id);
        return ResponseEntity.ok(mapperService.toComplaintResponse(saved, null));
    }

    @GetMapping("/audit-logs/verify")
    public ResponseEntity<Map<String, Object>> verifyAuditLogsChain(Principal principal) {
        String email = principal != null ? principal.getName() : null;
        if (email == null) {
            return ResponseEntity.status(org.springframework.http.HttpStatus.UNAUTHORIZED).build();
        }
        User current = userRepository.findByEmail(email).orElse(null);
        if (current == null) {
            return ResponseEntity.status(org.springframework.http.HttpStatus.UNAUTHORIZED).build();
        }
        if (current.getRole() != Role.SUPER_ADMIN) {
            throw new com.aram.legalaid.exception.ForbiddenException("Only Super Admins are authorized to verify the global audit chain integrity");
        }
        return ResponseEntity.ok(auditLogService.verifyAuditChain());
    }

    @GetMapping("/audit-logs")
    public ResponseEntity<Map<String, Object>> auditLogs(
            @RequestParam(value = "page", defaultValue = "0") int page,
            @RequestParam(value = "size", defaultValue = "10") int size,
            @RequestParam(value = "action", required = false) String action,
            @RequestParam(value = "role", required = false) String role,
            @RequestParam(value = "from", required = false) String from,
            @RequestParam(value = "to", required = false) String to,
            Principal principal
    ) {
        String email = principal != null ? principal.getName() : "admin@gmail.com";
        User admin = userRepository.findByEmail(email).orElse(null);
        String districtFilter = null;
        if (admin != null && admin.getDistrict() != null && !admin.getDistrict().isEmpty() && !"GLOBAL".equalsIgnoreCase(admin.getDistrict())) {
            districtFilter = admin.getDistrict();
        }

        List<AuditLog> allLogs = auditLogRepository.findAllByOrderByTimestampDesc();
        java.util.stream.Stream<AuditLog> logStream = allLogs.stream();

        if (districtFilter != null) {
            final String dist = districtFilter;
            logStream = logStream.filter(log -> {
                String performedBy = log.getPerformedBy();
                if (performedBy != null) {
                    Optional<User> u = userRepository.findByEmail(performedBy);
                    if (u.isPresent()) {
                        return dist.equalsIgnoreCase(u.get().getDistrict());
                    }
                }
                String details = log.getDetails();
                return details != null && details.toLowerCase().contains(dist.toLowerCase());
            });
        }
        
        if (action != null && !action.trim().isEmpty()) {
            String lowerAction = action.toLowerCase().trim();
            logStream = logStream.filter(log -> log.getAction().toLowerCase().contains(lowerAction));
        }
        
        if (role != null && !role.trim().isEmpty()) {
            String lowerRole = role.toLowerCase().trim();
            logStream = logStream.filter(log -> {
                String performedBy = log.getPerformedBy();
                if ("system".equals(performedBy.toLowerCase()) || "system ai".equals(performedBy.toLowerCase())) {
                    return "system".contains(lowerRole) || "ai".contains(lowerRole);
                }
                
                Optional<User> u = userRepository.findByEmail(performedBy);
                if (u.isPresent()) {
                    return u.get().getRole().name().toLowerCase().contains(lowerRole);
                }
                return false;
            });
        }
        
        if (from != null && !from.trim().isEmpty()) {
            try {
                java.time.LocalDateTime fromDate = java.time.LocalDate.parse(from.trim()).atStartOfDay();
                logStream = logStream.filter(log -> !log.getTimestamp().isBefore(fromDate));
            } catch (Exception e) {
                // ignore
            }
        }
        
        if (to != null && !to.trim().isEmpty()) {
            try {
                java.time.LocalDateTime toDate = java.time.LocalDate.parse(to.trim()).plusDays(1).atStartOfDay();
                logStream = logStream.filter(log -> log.getTimestamp().isBefore(toDate));
            } catch (Exception e) {
                // ignore
            }
        }
        
        List<AuditLog> filteredLogs = logStream.toList();
        
        int totalElements = filteredLogs.size();
        int totalPages = (int) Math.ceil((double) totalElements / size);
        
        int start = page * size;
        int end = Math.min(start + size, totalElements);
        
        List<AuditLog> paginated = (start < totalElements) ? filteredLogs.subList(start, end) : List.of();
        
        Map<String, Object> response = new java.util.HashMap<>();
        response.put("content", paginated);
        response.put("currentPage", page);
        response.put("totalElements", totalElements);
        response.put("totalPages", totalPages);
        response.put("size", size);
        
        return ResponseEntity.ok(response);
    }

    @GetMapping("/analytics/complaint-trends")
    public ResponseEntity<List<Map<String, Object>>> getComplaintTrends() {
        return ResponseEntity.ok(adminService.getComplaintTrends());
    }

    @GetMapping("/analytics/category-distribution")
    public ResponseEntity<List<Map<String, Object>>> getCategoryDistribution() {
        return ResponseEntity.ok(adminService.getCategoryDistribution());
    }

    @GetMapping("/analytics/volunteer-workload")
    public ResponseEntity<Map<String, Object>> getVolunteerWorkload() {
        return ResponseEntity.ok(adminService.getVolunteerWorkload());
    }

    @GetMapping("/analytics/volunteer-activity")
    public ResponseEntity<Map<String, Object>> getVolunteerActivity() {
        return ResponseEntity.ok(volunteerActivityService.getOverallOverview());
    }

    @GetMapping("/reports")
    public ResponseEntity<AdminDashboardResponse> reports() {
        return ResponseEntity.ok(adminService.dashboard());
    }

    @GetMapping("/users/export")
    public ResponseEntity<byte[]> exportUsers(@RequestParam(value = "role", defaultValue = "CITIZEN") Role role, Principal principal) throws IOException {
        List<User> users = userRepository.findByRole(role);
        byte[] excelData = ExcelExportUtil.exportUsersToExcel(users);
        String adminName = principal != null ? principal.getName() : "admin@gmail.com";
        auditLogService.log("EXCEL_EXPORT", adminName, "Exported " + role + " users list to Excel.");

        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.parseMediaType("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"));
        headers.setContentDispositionFormData("attachment", role.name().toLowerCase() + "_users.xlsx");
        headers.setCacheControl("must-revalidate, post-check=0, pre-check=0");

        return ResponseEntity.ok().headers(headers).body(excelData);
    }

    @PostMapping({"/helpers", "/volunteers"})
    public ResponseEntity<Map<String, Object>> createHelper(@Valid @RequestBody CreateVolunteerRequest request, Principal principal) {
        return inviteHelper(request, principal);
    }

    @PostMapping("/helpers/invite")
    public ResponseEntity<Map<String, Object>> inviteHelper(@Valid @RequestBody CreateVolunteerRequest request, Principal principal) {
        if (!emailService.isMailConfigured()) {
            return ResponseEntity.status(org.springframework.http.HttpStatus.SERVICE_UNAVAILABLE).body(Map.of(
                "success", false,
                "error", "MAIL_NOT_CONFIGURED",
                "message", "Email service is not configured. Configure SMTP settings before inviting a Legal Guide."
            ));
        }
        if (userRepository.existsByEmail(request.email())) {
            throw new com.aram.legalaid.exception.BadRequestException("Email already exists");
        }
        if (userRepository.existsByMobile(request.mobile())) {
            throw new com.aram.legalaid.exception.BadRequestException("Mobile number already exists");
        }

        String adminName = principal != null ? principal.getName() : "admin@gmail.com";
        User currentUser = userRepository.findByEmail(adminName).orElse(null);
        String district = request.district();
        if (currentUser != null && currentUser.getRole() == Role.ADMIN && currentUser.getDistrict() != null && !currentUser.getDistrict().equalsIgnoreCase("GLOBAL")) {
            district = currentUser.getDistrict();
        } else if (district == null || district.trim().isEmpty()) {
            district = "Salem";
        }

        String token = UUID.randomUUID().toString();
        GuideInvitation invitation = new GuideInvitation();
        invitation.setEmail(request.email().trim().toLowerCase());
        invitation.setToken(token);
        invitation.setName(request.name().trim());
        invitation.setDistrict(district);
        invitation.setLanguages(request.languagesKnown());
        invitation.setSpecializations(request.specializationCategories());
        invitation.setWomenSensitive(request.canHandleSensitiveCases());
        invitation.setExpiryTime(LocalDateTime.now().plusDays(7));
        guideInvitationRepository.save(invitation);

        User helper = new User();
        helper.setName(request.name().trim());
        helper.setEmail(request.email().trim().toLowerCase());
        helper.setMobile(request.mobile().trim());
        helper.setRole(Role.HELPER);
        helper.setStatus(UserStatus.INACTIVE); // Pending activation
        helper.setHelperVerified(false);

        // Random secure password to prevent direct logins before acceptance
        helper.setPasswordHash(passwordEncoder.encode(UUID.randomUUID().toString()));
        helper.setForcePasswordChange(true);
        helper.setGender(request.gender() != null ? request.gender() : "OTHER");
        helper.setDistrict(district);
        helper.setLanguagesKnown(request.languagesKnown() != null ? request.languagesKnown() : "Tamil,English");
        helper.setSpecializationCategories(request.specializationCategories() != null ? request.specializationCategories() : "GENERAL_LEGAL_AID");
        helper.setMaxActiveCases(request.maxActiveCases() > 0 ? request.maxActiveCases() : 5);
        helper.setWomenSupportTrained(request.womenSupportTrained());
        helper.setCanHandleSensitiveCases(request.canHandleSensitiveCases());
        helper.setServiceArea(request.serviceArea() != null ? request.serviceArea() : "Legal Triage");
        helper.setSubSpecializations(request.subSpecializations() != null ? request.subSpecializations() : "General Practice");
        helper.setExperienceLevel(request.experienceLevel() != null ? request.experienceLevel() : "Intermediate");
        helper.setAvailabilityStatus("UNAVAILABLE");
        helper.setCurrentActiveCases(0);

        User saved = userRepository.save(helper);

        // Create LegalGuideProfile
        com.aram.legalaid.model.LegalGuideProfile guideProfile = new com.aram.legalaid.model.LegalGuideProfile();
        guideProfile.setUserId(saved.getId());
        guideProfile.setFullName(saved.getName());
        guideProfile.setEmail(saved.getEmail());
        guideProfile.setPhone(saved.getMobile());
        guideProfile.setGender(saved.getGender());
        guideProfile.setDistrict(saved.getDistrict());
        guideProfile.setServiceAreas(saved.getServiceArea());
        guideProfile.setLanguagesKnown(saved.getLanguagesKnown());
        guideProfile.setExpertiseCategories(saved.getSpecializationCategories());

        int expYears = 2;
        try {
            if (saved.getExperienceLevel() != null) {
                String expStr = saved.getExperienceLevel().replaceAll("[^0-9]", "");
                if (!expStr.isEmpty()) expYears = Integer.parseInt(expStr);
            }
        } catch (Exception e) {}
        guideProfile.setExperienceYears(expYears);
        guideProfile.setMaxCaseCapacity(saved.getMaxActiveCases());
        guideProfile.setCurrentWorkload(0);
        guideProfile.setAvailable(false);
        guideProfile.setWomenSupportTrained(saved.isWomenSupportTrained());
        guideProfile.setVerificationStatus("INVITED");
        guideProfileRepository.save(guideProfile);

        // Create performance profile (Level 1 Beginner, credits = 0)
        com.aram.legalaid.model.LegalGuidePerformanceProfile perf = levelService.getOrCreatePerformanceProfile(saved.getId());
        perf.setCurrentLevelNumber(1);
        perf.setCurrentLevelName("Beginner Legal Guide");
        perf.setCreditScore(0);
        performanceProfileRepository.save(perf);

        String inviteLink = frontendUrl + "/activate-account?token=" + token;
        emailService.sendGuideInvitationEmail(request.email().trim().toLowerCase(), request.name().trim(), district, inviteLink);

        auditLogService.log("LEGAL_GUIDE_INVITED", adminName, "Admin invited Legal Guide: " + request.email() + " (district: " + district + ")");

        return ResponseEntity.ok(Map.of(
            "success", true,
            "message", "Legal Guide invitation email sent successfully",
            "token", token,
            "inviteLink", inviteLink,
            "user", mapperService.toUserResponse(saved)
        ));
    }

    @GetMapping("/complaints/{id}/recommend-volunteers")
    public ResponseEntity<List<Map<String, Object>>> recommendVolunteersForComplaint(@PathVariable Long id, Principal principal) {
        Complaint complaint = complaintRepository.findById(id).orElseThrow(() -> new com.aram.legalaid.exception.ResourceNotFoundException("Complaint not found"));
        
        if (principal != null) {
            User admin = userRepository.findByEmail(principal.getName()).orElse(null);
            if (admin != null && admin.getRole() == Role.ADMIN) {
                if (admin.getDistrict() != null && !admin.getDistrict().isEmpty() && !"GLOBAL".equalsIgnoreCase(admin.getDistrict())) {
                    if (complaint.getDistrict() != null && !admin.getDistrict().equalsIgnoreCase(complaint.getDistrict())) {
                        throw new com.aram.legalaid.exception.ForbiddenException("Access Denied: You cannot recommend volunteers for complaints outside your assigned district (" + admin.getDistrict() + ")");
                    }
                }
            }
        }
        
        String district = complaint.getDistrict();
        List<User> activeVolunteers = userRepository.findByRole(Role.HELPER).stream()
                .filter(u -> u.getStatus() == UserStatus.ACTIVE)
                .filter(u -> district == null || district.equalsIgnoreCase(u.getDistrict()))
                .toList();
        
        List<Map<String, Object>> volunteerPayloads = activeVolunteers.stream().map(v -> {
            Map<String, Object> map = new java.util.HashMap<>();
            map.put("id", v.getId());
            map.put("name", v.getName());
            map.put("gender", v.getGender() != null ? v.getGender().toUpperCase() : "ANY");
            
            String langs = v.getLanguagesKnown();
            map.put("languagesKnown", langs != null ? List.of(langs.split(",")) : List.of("English"));
            
            map.put("district", v.getDistrict() != null ? v.getDistrict() : "Coimbatore");
            
            String specs = v.getSpecializationCategories();
            map.put("specializationCategories", specs != null ? List.of(specs.split(",")) : List.of());
            
            map.put("maxActiveCases", v.getMaxActiveCases());
            map.put("currentActiveCases", v.getCurrentActiveCases());
            map.put("availabilityStatus", v.getAvailabilityStatus());
            map.put("womenSupportTrained", v.isWomenSupportTrained());
            map.put("supportsTanglish", v.isSupportsTanglish());
            map.put("supportsHinglish", v.isSupportsHinglish());

            int eloRating = performanceProfileRepository.findByLegalGuideId(v.getId())
                    .map(LegalGuidePerformanceProfile::getEloRating)
                    .orElse(1000);
            double averageRating = performanceProfileRepository.findByLegalGuideId(v.getId())
                    .map(LegalGuidePerformanceProfile::getAverageRating)
                    .orElse(0.0);
            int feedbackCount = performanceProfileRepository.findByLegalGuideId(v.getId())
                    .map(LegalGuidePerformanceProfile::getCasesConfirmedResolved)
                    .orElse(0);

            map.put("eloRating", eloRating);
            map.put("averageRating", averageRating);
            map.put("feedbackCount", feedbackCount);
            return map;
        }).toList();
        
        String catCode = complaint.getCategory() != null ? complaint.getCategory().name() : "GENERAL_LEGAL_AID";
        boolean preferWoman = complaint.isSensitive() || complaint.isWomenSensitive() || com.aram.legalaid.enums.HelperGender.FEMALE == complaint.getPreferredHelperGender();
        
        List<Map<String, Object>> recommendations = aiClientService.recommendVolunteers(
            complaint.getComplaintCustomId(),
            catCode,
            complaint.getLanguage(),
            preferWoman,
            complaint.getDistrict(),
            volunteerPayloads
        );
        
        return ResponseEntity.ok(recommendations);
    }

    @PatchMapping("/complaints/{id}/assign-volunteer")
    public ResponseEntity<ComplaintResponse> assignVolunteer(
            @PathVariable Long id, 
            @RequestBody Map<String, Object> body, 
            Principal principal) {
        Complaint complaint = complaintRepository.findById(id).orElseThrow(() -> new com.aram.legalaid.exception.ResourceNotFoundException("Complaint not found"));
        
        if (principal != null) {
            User admin = userRepository.findByEmail(principal.getName()).orElse(null);
            if (admin != null && admin.getRole() == Role.ADMIN) {
                if (admin.getDistrict() != null && !admin.getDistrict().isEmpty() && !"GLOBAL".equalsIgnoreCase(admin.getDistrict())) {
                    if (complaint.getDistrict() != null && !admin.getDistrict().equalsIgnoreCase(complaint.getDistrict())) {
                        throw new com.aram.legalaid.exception.ForbiddenException("Access Denied: You cannot assign volunteers to complaints outside your assigned district (" + admin.getDistrict() + ")");
                    }
                }
            }
        }

        Long volunteerId = ((Number) body.get("volunteerId")).longValue();
        User volunteer = userRepository.findById(volunteerId).orElseThrow(() -> new com.aram.legalaid.exception.ResourceNotFoundException("Volunteer not found"));
        
        if (volunteer.getStatus() != UserStatus.ACTIVE) {
            throw new com.aram.legalaid.exception.BadRequestException("Selected volunteer is not active (status: " + volunteer.getStatus() + ").");
        }

        if (volunteer.getAvailabilityStatus() != null && !"AVAILABLE".equalsIgnoreCase(volunteer.getAvailabilityStatus())) {
            throw new com.aram.legalaid.exception.BadRequestException("Selected volunteer is currently unavailable (" + volunteer.getAvailabilityStatus() + ").");
        }

        String overrideReason = (String) body.get("overrideReason");

        // Check volunteer capacity
        if (volunteer.getCurrentActiveCases() >= volunteer.getMaxActiveCases()) {
            if (overrideReason == null || overrideReason.trim().isEmpty()) {
                throw new com.aram.legalaid.exception.BadRequestException("Volunteer has reached maximum case capacity (" + volunteer.getMaxActiveCases() + " cases). An override reason is required.");
            }
        }

        // Check cross-district assignment
        if (complaint.getDistrict() != null && volunteer.getDistrict() != null && !complaint.getDistrict().equalsIgnoreCase(volunteer.getDistrict())) {
            if (overrideReason == null || overrideReason.trim().isEmpty()) {
                throw new com.aram.legalaid.exception.BadRequestException("Volunteer is registered in " + volunteer.getDistrict() + " but complaint is in " + complaint.getDistrict() + ". Cross-district assignment requires an override reason.");
            }
        }

        boolean isSensitiveCase = complaint.isSensitive() || complaint.isWomenSensitive() || com.aram.legalaid.enums.HelperGender.FEMALE == complaint.getPreferredHelperGender();
        if (isSensitiveCase && !"FEMALE".equalsIgnoreCase(volunteer.getGender())) {
            if (overrideReason == null || overrideReason.trim().isEmpty()) {
                throw new com.aram.legalaid.exception.BadRequestException("Gender preference override requires a specified reason.");
            }
            complaint.setAssignmentOverrideReason(overrideReason);
            String adminName = principal != null ? principal.getName() : "admin@gmail.com";
            auditLogService.log("VOLUNTEER_GENDER_OVERRIDE", adminName, 
                "Admin assigned male volunteer " + volunteer.getEmail() + " to sensitive complaint ID " + id + ". Reason: " + overrideReason);
        } else if (overrideReason != null && !overrideReason.trim().isEmpty()) {
            complaint.setAssignmentOverrideReason(overrideReason);
            String adminName = principal != null ? principal.getName() : "admin@gmail.com";
            auditLogService.log("VOLUNTEER_ASSIGNMENT_OVERRIDE", adminName,
                "Admin override applied for assignment of volunteer " + volunteer.getEmail() + " to complaint ID " + id + ". Reason: " + overrideReason);
        }
        
        if (complaint.getAssignedHelper() != null) {
            User oldHelper = complaint.getAssignedHelper();
            oldHelper.setCurrentActiveCases(Math.max(0, oldHelper.getCurrentActiveCases() - 1));
            userRepository.save(oldHelper);
        }
        
        complaint.setAssignedHelper(volunteer);
        complaint.setStatus(ComplaintStatus.HELPER_ASSIGNED);
        Complaint saved = complaintRepository.save(complaint);
        
        volunteer.setCurrentActiveCases(volunteer.getCurrentActiveCases() + 1);
        userRepository.save(volunteer);
        
        String adminName = principal != null ? principal.getName() : "admin@gmail.com";
        auditLogService.log("COMPLAINT_ASSIGNED", adminName, "Assigned volunteer " + volunteer.getEmail() + " to complaint ID " + id);
        
        try {
            aiClientService.syncComplaint(
                saved.getComplaintCustomId(),
                saved.getStatus().name(),
                volunteer.getId().toString(),
                volunteer.getName(),
                "Guide assigned by administrator."
            );
        } catch (Exception e) {
            System.err.println("FastAPI sync failed: " + e.getMessage());
        }

        // Email notifications
        if (saved.getUser() != null && saved.getUser().getEmail() != null) {
            try {
                emailService.sendGuideAssignedEmail(
                    saved.getUser().getEmail(),
                    saved.getUser().getName(),
                    saved.getComplaintCustomId(),
                    volunteer.getName()
                );
            } catch (Exception e) {
                System.err.println("Failed to send guide assignment email to citizen: " + e.getMessage());
            }
        }
        if (volunteer.getEmail() != null) {
            try {
                emailService.sendGuideNewCaseEmail(
                    volunteer.getEmail(),
                    volunteer.getName(),
                    saved.getComplaintCustomId(),
                    saved.getCategory() != null ? saved.getCategory().name() : "GENERAL",
                    saved.getDistrict(),
                    saved.getLanguage() != null ? saved.getLanguage() : "ENGLISH"
                );
            } catch (Exception e) {
                System.err.println("Failed to send new case email to volunteer: " + e.getMessage());
            }
        }

        return ResponseEntity.ok(mapperService.toComplaintResponse(saved, null));
    }

    @PutMapping("/complaints/{id}/correct-ai")
    public ResponseEntity<ComplaintResponse> correctAi(
            @PathVariable Long id,
            @RequestBody Map<String, Object> body,
            Principal principal
    ) {
        User currentUser = requireCurrentUser(principal);
        Complaint complaint = complaintRepository.findById(id)
                .orElseThrow(() -> new com.aram.legalaid.exception.ResourceNotFoundException("Complaint not found"));
        enforceDistrictScope(currentUser, complaint.getDistrict());

        AIResult aiResult = aiResultRepository.findByComplaint(complaint)
                .orElseThrow(() -> new com.aram.legalaid.exception.ResourceNotFoundException("AI Result not found"));

        String correctedCatStr = (String) body.get("correctedCategory");
        String correctedPrioStr = (String) body.get("correctedPriority");
        String correctedAuthStr = (String) body.get("correctedAuthority");
        String reason = (String) body.get("correctionReason");

        // Save log
        com.aram.legalaid.model.AiCorrectionLog log = new com.aram.legalaid.model.AiCorrectionLog();
        log.setComplaintId(complaint.getId());
        log.setModelVersion(aiResult.getModelVersion());
        log.setOriginalCategory(complaint.getCategory() != null ? complaint.getCategory().name() : "GENERAL_LEGAL_AID");
        log.setOriginalPriority(complaint.getPriority() != null ? complaint.getPriority().name() : "LOW");
        log.setOriginalAuthority(complaint.getAuthority() != null ? complaint.getAuthority() : "");

        if (correctedCatStr != null) {
            com.aram.legalaid.enums.ComplaintCategory correctedCat = com.aram.legalaid.enums.ComplaintCategory.valueOf(correctedCatStr);
            complaint.setCategory(correctedCat);
            aiResult.setCategory(correctedCat);
            log.setCorrectedCategory(correctedCatStr);
        }
        if (correctedPrioStr != null) {
            com.aram.legalaid.enums.PriorityLevel correctedPrio = com.aram.legalaid.enums.PriorityLevel.valueOf(correctedPrioStr);
            complaint.setPriority(correctedPrio);
            aiResult.setPriority(correctedPrio);
            log.setCorrectedPriority(correctedPrioStr);
        }
        if (correctedAuthStr != null) {
            complaint.setAuthority(correctedAuthStr);
            aiResult.setRecommendedAuthority(correctedAuthStr);
            log.setCorrectedAuthority(correctedAuthStr);
        }
        
        log.setCorrectionReason(reason);
        
        String adminName = principal != null ? principal.getName() : "admin@gmail.com";
        User admin = userRepository.findByEmail(adminName).orElse(null);
        if (admin != null) {
            log.setCorrectedByAdminId(admin.getId());
        }
        
        aiResultRepository.save(aiResult);
        complaintRepository.save(complaint);
        aiCorrectionLogRepository.save(log);

        auditLogService.log("AI_TRIAGE_CORRECTED", adminName, "Admin corrected AI result for complaint ID " + id + ". Reason: " + reason);

        return ResponseEntity.ok(mapperService.toComplaintResponse(complaint, aiResult));
    }

    @GetMapping("/ai/correction-logs/export-csv")
    public ResponseEntity<byte[]> exportCorrectionLogsCSV(Principal principal) {
        User currentUser = requireCurrentUser(principal);
        if (!isSuperAdminUser(currentUser)) {
            throw new com.aram.legalaid.exception.ForbiddenException("Super Admin access required for CSV export");
        }
        List<com.aram.legalaid.model.AiCorrectionLog> logs = aiCorrectionLogRepository.findAll();
        StringBuilder csv = new StringBuilder();
        csv.append("id,complaintId,modelVersion,originalCategory,correctedCategory,originalPriority,correctedPriority,originalAuthority,correctedAuthority,correctionReason,correctedByAdminId,createdAt\n");
        for (com.aram.legalaid.model.AiCorrectionLog log : logs) {
            csv.append(log.getId()).append(",")
               .append(log.getComplaintId()).append(",")
               .append(escapeCsv(log.getModelVersion())).append(",")
               .append(escapeCsv(log.getOriginalCategory())).append(",")
               .append(escapeCsv(log.getCorrectedCategory())).append(",")
               .append(escapeCsv(log.getOriginalPriority())).append(",")
               .append(escapeCsv(log.getCorrectedPriority())).append(",")
               .append(escapeCsv(log.getOriginalAuthority())).append(",")
               .append(escapeCsv(log.getCorrectedAuthority())).append(",")
               .append(escapeCsv(log.getCorrectionReason())).append(",")
               .append(log.getCorrectedByAdminId()).append(",")
               .append(log.getCreatedAt()).append("\n");
        }
        
        byte[] csvData = csv.toString().getBytes(java.nio.charset.StandardCharsets.UTF_8);
        String adminName = principal != null ? principal.getName() : "admin@gmail.com";
        auditLogService.log("CSV_EXPORT", adminName, "Exported AI correction logs to CSV.");

        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.parseMediaType("text/csv"));
        headers.setContentDispositionFormData("attachment", "ai_correction_logs.csv");
        headers.setCacheControl("must-revalidate, post-check=0, pre-check=0");

        return ResponseEntity.ok().headers(headers).body(csvData);
    }
    
    private String escapeCsv(String val) {
        if (val == null) return "";
        if (val.contains(",") || val.contains("\"") || val.contains("\n")) {
            return "\"" + val.replace("\"", "\"\"") + "\"";
        }
        return val;
    }

    public static final List<String> TN_DISTRICTS = List.of(
        "Ariyalur", "Chengalpattu", "Chennai", "Coimbatore", "Cuddalore",
        "Dharmapuri", "Dindigul", "Erode", "Kallakurichi", "Kanchipuram",
        "Kanyakumari", "Karur", "Krishnagiri", "Madurai", "Mayiladuthurai",
        "Nagapattinam", "Namakkal", "Nilgiris", "Perambalur", "Pudukkottai",
        "Ramanathapuram", "Ranipet", "Salem", "Sivaganga", "Tenkasi",
        "Thanjavur", "Theni", "Thoothukudi", "Tiruchirappalli", "Tirupathur",
        "Tiruppur", "Tiruvallur", "Tiruvannamalai", "Tiruvarur", "Tirunelveli",
        "Vellore", "Viluppuram", "Virudhunagar"
    );

    @GetMapping("/districts/metrics")
    public ResponseEntity<List<Map<String, Object>>> getDistrictMetrics(Principal principal) {
        User currentUser = requireCurrentUser(principal);
        boolean isSuperAdmin = isSuperAdminUser(currentUser);
        List<Complaint> allComplaints = complaintRepository.findAll();
        List<User> allUsers = userRepository.findAll();

        List<String> targetDistricts = isSuperAdmin
                ? TN_DISTRICTS
                : TN_DISTRICTS.stream()
                    .filter(d -> currentUser.getDistrict() != null && d.equalsIgnoreCase(currentUser.getDistrict().trim()))
                    .toList();

        List<Map<String, Object>> result = new java.util.ArrayList<>();
        for (String dist : targetDistricts) {
            String distLower = dist.trim().toLowerCase();

            List<Complaint> distComplaints = allComplaints.stream()
                .filter(c -> c.getDistrict() != null && c.getDistrict().trim().equalsIgnoreCase(distLower))
                .toList();

            long totalCases = distComplaints.size();
            long pendingCases = distComplaints.stream()
                .filter(c -> c.getStatus() != ComplaintStatus.RESOLVED && c.getStatus() != ComplaintStatus.REJECTED && c.getStatus() != ComplaintStatus.DELETED)
                .count();
            long resolvedCases = distComplaints.stream()
                .filter(c -> c.getStatus() == ComplaintStatus.RESOLVED)
                .count();

            List<User> distUsers = allUsers.stream()
                .filter(u -> u.getDistrict() != null && u.getDistrict().trim().equalsIgnoreCase(distLower))
                .toList();

            long guidesCount = distUsers.stream()
                .filter(u -> (u.getRole() == Role.HELPER) && u.getStatus() != UserStatus.DELETED)
                .count();

            long citizensCount = distUsers.stream()
                .filter(u -> u.getRole() == Role.CITIZEN && u.getStatus() != UserStatus.DELETED)
                .count();

            User admin = distUsers.stream()
                .filter(u -> u.getRole() == Role.ADMIN && u.getStatus() != UserStatus.DELETED)
                .findFirst()
                .orElse(null);

            Map<String, Object> distMap = new java.util.HashMap<>();
            distMap.put("name", dist);
            distMap.put("district", dist);
            distMap.put("caseCount", totalCases);
            distMap.put("totalComplaints", totalCases);
            distMap.put("pendingCount", pendingCases);
            distMap.put("pendingComplaints", pendingCases);
            distMap.put("resolvedCount", resolvedCases);
            distMap.put("resolvedComplaints", resolvedCases);
            distMap.put("guidesCount", guidesCount);
            distMap.put("totalGuides", guidesCount);
            distMap.put("citizensCount", citizensCount);
            distMap.put("hasActiveAdmin", admin != null && admin.getStatus() == UserStatus.ACTIVE);
            distMap.put("adminName", admin != null ? admin.getName() : "Unassigned");
            if (isSuperAdmin) {
                distMap.put("adminEmail", admin != null ? admin.getEmail() : null);
                distMap.put("adminMobile", admin != null ? admin.getMobile() : null);
            }
            distMap.put("adminStatus", admin != null ? admin.getStatus().name() : "UNASSIGNED");

            result.add(distMap);
        }

        return ResponseEntity.ok(result);
    }

    public record CreateAdminDirectRequest(
        @jakarta.validation.constraints.NotBlank String name,
        @jakarta.validation.constraints.NotBlank @jakarta.validation.constraints.Email String email,
        @jakarta.validation.constraints.NotBlank String mobile,
        @jakarta.validation.constraints.NotBlank String district,
        String designation,
        String password
    ) {}

    @PostMapping("/superadmin/admins/create")
    public ResponseEntity<?> createAdminDirectly(@Valid @RequestBody CreateAdminDirectRequest request, Principal principal) {
        User currentUser = requireCurrentUser(principal);
        if (!isSuperAdminUser(currentUser)) {
            throw new com.aram.legalaid.exception.ForbiddenException("Super Admin access required");
        }
        String currentEmail = currentUser.getEmail();

        if (request.district() == null || request.district().trim().isEmpty()) {
            throw new com.aram.legalaid.exception.BadRequestException("District is required");
        }

        String email = request.email().trim().toLowerCase();
        User existingUser = userRepository.findByEmail(email).orElse(null);
        if (existingUser != null) {
            existingUser.setName(request.name().trim());
            existingUser.setMobile(request.mobile().trim());
            existingUser.setRole(Role.ADMIN);
            existingUser.setStatus(UserStatus.ACTIVE);
            existingUser.setDistrict(request.district().trim());
            existingUser.setSpecialization(request.designation() != null ? request.designation() : "Regional Administrator");
            if (request.password() != null && !request.password().trim().isEmpty()) {
                existingUser.setPasswordHash(passwordEncoder.encode(request.password().trim()));
            }
            User saved = userRepository.save(existingUser);
            auditLogService.log("ADMIN_UPDATED", currentEmail, "Updated Admin: " + saved.getEmail() + " for region: " + saved.getDistrict());
            return ResponseEntity.ok(Map.of(
                "success", true,
                "message", "Regional Admin updated successfully",
                "user", mapperService.toUserResponse(saved)
            ));
        }

        if (request.password() == null || request.password().trim().length() < 8) {
            return ResponseEntity.badRequest().body(Map.of(
                "success", false,
                "message", "Password is required and must be at least 8 characters long when creating a Regional Admin."
            ));
        }
        String pass = request.password().trim();

        User admin = new User();
        admin.setName(request.name().trim());
        admin.setEmail(email);
        admin.setMobile(request.mobile().trim());
        admin.setRole(Role.ADMIN);
        admin.setStatus(UserStatus.ACTIVE);
        admin.setDistrict(request.district().trim());
        admin.setSpecialization(request.designation() != null ? request.designation() : "Regional Administrator");
        admin.setPasswordHash(passwordEncoder.encode(pass));
        User saved = userRepository.save(admin);

        auditLogService.log("ADMIN_CREATED", currentEmail, "Created Regional Admin: " + admin.getEmail() + " for region: " + admin.getDistrict());

        return ResponseEntity.ok(Map.of(
            "success", true,
            "message", "Regional Admin created successfully",
            "user", mapperService.toUserResponse(saved)
        ));
    }

    public record RegionalAdminInviteRequest(
        @jakarta.validation.constraints.NotBlank String name,
        @jakarta.validation.constraints.NotBlank @jakarta.validation.constraints.Email String email,
        @jakarta.validation.constraints.NotBlank String mobile,
        @jakarta.validation.constraints.NotBlank String district,
        String designation
    ) {}

    @PostMapping("/superadmin/admins/invite")
    public ResponseEntity<?> inviteAdmin(@Valid @RequestBody RegionalAdminInviteRequest request, Principal principal) {
        // Enforce SUPER_ADMIN role validation server-side
        String currentEmail = principal != null ? principal.getName() : "superadmin@gmail.com";
        User currentUser = userRepository.findByEmail(currentEmail).orElse(null);
        if (currentUser == null || currentUser.getRole() != Role.SUPER_ADMIN) {
            throw new com.aram.legalaid.exception.ForbiddenException("Super Admin access required");
        }

        // Validate district parameters
        if (request.district() == null || request.district().trim().isEmpty()) {
            throw new com.aram.legalaid.exception.BadRequestException("District is required");
        }

        // Allow primary + backup (up to 2 active Regional Admins per district)
        List<User> activeAdmins = userRepository.findByRoleAndDistrict(Role.ADMIN, request.district());
        long activeAdminCount = activeAdmins.stream().filter(u -> u.getStatus() == UserStatus.ACTIVE).count();
        if (activeAdminCount >= 2) {
            throw new com.aram.legalaid.exception.BadRequestException("This district already has 2 active Regional Admins (primary and backup).");
        }

        // Enforce user email unique check
        if (userRepository.existsByEmail(request.email().trim().toLowerCase())) {
            throw new com.aram.legalaid.exception.BadRequestException("Email address already registered.");
        }

        String token = UUID.randomUUID().toString();
        GuideInvitation invitation = new GuideInvitation();
        invitation.setEmail(request.email().trim().toLowerCase());
        invitation.setToken(token);
        invitation.setName(request.name().trim());
        invitation.setDistrict(request.district());
        invitation.setRole("ADMIN");
        invitation.setExpiryTime(LocalDateTime.now().plusHours(24));
        guideInvitationRepository.save(invitation);

        User admin = new User();
        admin.setName(request.name().trim());
        admin.setEmail(request.email().trim().toLowerCase());
        admin.setMobile(request.mobile().trim());
        admin.setRole(Role.ADMIN);
        admin.setStatus(UserStatus.INVITED);
        admin.setDistrict(request.district());
        admin.setSpecialization(request.designation());
        admin.setPasswordHash(passwordEncoder.encode(UUID.randomUUID().toString())); // Scrambled initial hash
        userRepository.save(admin);

        boolean mailConfigured = emailService.isMailConfigured();
        String inviteLink = frontendUrl + "/activate-account?token=" + token;
        try {
            emailService.sendAdminInvitationEmail(admin.getEmail(), admin.getName(), admin.getDistrict(), inviteLink);
        } catch (Exception e) {
            System.err.println("Failed to send admin invitation email: " + e.getMessage());
        }

        auditLogService.log("ADMIN_INVITED", currentEmail, "Super Admin invited Regional Admin: " + admin.getEmail() + " for region: " + admin.getDistrict());

        return ResponseEntity.ok(Map.of(
            "success", true,
            "message", mailConfigured
                    ? "Invitation sent to " + admin.getEmail() + " for " + admin.getDistrict() + "."
                    : "Invitation created. Email service is disabled — share the activation link manually.",
            "emailSent", mailConfigured,
            "token", token,
            "inviteLink", inviteLink
        ));
    }

    @PostMapping("/superadmin/invitations/resend")
    public ResponseEntity<?> resendInvitation(@RequestBody Map<String, String> body, Principal principal) {
        String currentEmail = principal != null ? principal.getName() : "superadmin@gmail.com";
        User currentUser = userRepository.findByEmail(currentEmail).orElse(null);
        if (currentUser == null || currentUser.getRole() != Role.SUPER_ADMIN) {
            throw new com.aram.legalaid.exception.ForbiddenException("Super Admin access required");
        }
        
        String targetEmail = body.get("email");
        if (targetEmail == null || targetEmail.trim().isEmpty()) {
            throw new com.aram.legalaid.exception.BadRequestException("Email address is required");
        }

        User targetUser = userRepository.findByEmail(targetEmail.trim().toLowerCase())
                .orElseThrow(() -> new com.aram.legalaid.exception.ResourceNotFoundException("User not found"));

        if (targetUser.getStatus() == UserStatus.ACTIVE) {
            throw new com.aram.legalaid.exception.BadRequestException("This account is already active.");
        }

        // Check if there is an existing invitation
        List<GuideInvitation> invitations = guideInvitationRepository.findAll().stream()
                .filter(i -> i.getEmail().equalsIgnoreCase(targetEmail.trim()))
                .toList();

        if (invitations.isEmpty()) {
            throw new com.aram.legalaid.exception.ResourceNotFoundException("No invitation history found for this email");
        }

        // Invalidate old invitations
        for (GuideInvitation invite : invitations) {
            invite.setUsed(true);
            guideInvitationRepository.save(invite);
        }

        // Generate new token
        String token = UUID.randomUUID().toString();
        GuideInvitation newInvite = new GuideInvitation();
        newInvite.setEmail(targetEmail.trim().toLowerCase());
        newInvite.setToken(token);
        newInvite.setName(targetUser.getName());
        newInvite.setDistrict(targetUser.getDistrict());
        
        // Match the role
        String roleStr = targetUser.getRole() == Role.ADMIN ? "ADMIN" : "HELPER";
        newInvite.setRole(roleStr);

        int expiryHours = targetUser.getRole() == Role.ADMIN ? 24 : 168; // 24 hours for Admin, 7 days for Guides
        newInvite.setExpiryTime(LocalDateTime.now().plusHours(expiryHours));
        guideInvitationRepository.save(newInvite);

        String inviteLink = targetUser.getRole() == Role.ADMIN
                ? frontendUrl + "/activate-account?token=" + token
                : frontendUrl + "/accept-invitation?token=" + token;

        try {
            if (targetUser.getRole() == Role.ADMIN) {
                emailService.sendAdminInvitationEmail(targetUser.getEmail(), targetUser.getName(), targetUser.getDistrict(), inviteLink);
            } else {
                emailService.sendGuideInvitationEmail(targetUser.getEmail(), targetUser.getName(), targetUser.getDistrict(), inviteLink);
            }
        } catch (Exception e) {
            System.err.println("Failed to resend invitation email: " + e.getMessage());
        }

        auditLogService.log("INVITATION_RESENT", currentEmail, "Resent invitation token to: " + targetUser.getEmail());

        return ResponseEntity.ok(Map.of(
            "success", true,
            "message", "Invitation link resent successfully",
            "token", token,
            "inviteLink", inviteLink
        ));
    }

    @PutMapping({"/superadmin/users/{id}/status", "/users/{id}/status"})
    public ResponseEntity<?> updateUserStatus(@PathVariable Long id, @RequestBody Map<String, String> body, Principal principal) {
        String currentEmail = principal != null ? principal.getName() : "superadmin@gmail.com";
        User currentUser = userRepository.findByEmail(currentEmail).orElse(null);

        User targetUser = userRepository.findById(id)
                .orElseThrow(() -> new com.aram.legalaid.exception.ResourceNotFoundException("User not found"));

        boolean isSuperAdmin = isSuperAdminUser(currentUser);

        boolean isRegionalAdminForHelper = currentUser != null &&
                currentUser.getRole() == Role.ADMIN &&
                targetUser.getRole() == Role.HELPER &&
                targetUser.getDistrict() != null &&
                targetUser.getDistrict().equalsIgnoreCase(currentUser.getDistrict());

        if (!isSuperAdmin && !isRegionalAdminForHelper) {
            throw new com.aram.legalaid.exception.ForbiddenException("Administrative authority required to update user status");
        }

        String statusStr = body.get("status");
        if (statusStr == null || statusStr.trim().isEmpty()) {
            throw new com.aram.legalaid.exception.BadRequestException("Status value is required");
        }

        UserStatus newStatus = UserStatus.valueOf(statusStr.trim().toUpperCase());

        if (newStatus != UserStatus.ACTIVE && targetUser.getRole() == Role.SUPER_ADMIN) {
            long activeSuperAdmins = userRepository.findByRole(Role.SUPER_ADMIN).stream()
                    .filter(u -> u.getStatus() == UserStatus.ACTIVE)
                    .count();
            if (activeSuperAdmins <= 1) {
                throw new com.aram.legalaid.exception.BadRequestException("Cannot disable the last active Super Admin account.");
            }
        }

        if (newStatus == UserStatus.ACTIVE && targetUser.getRole() == Role.ADMIN) {
            // Allow primary + backup (up to 2 active Regional Admins per district)
            List<User> activeAdmins = userRepository.findByRoleAndDistrict(Role.ADMIN, targetUser.getDistrict());
            long otherActiveCount = activeAdmins.stream()
                    .filter(u -> u.getStatus() == UserStatus.ACTIVE && !u.getId().equals(targetUser.getId()))
                    .count();
            if (otherActiveCount >= 2) {
                throw new com.aram.legalaid.exception.BadRequestException("This district already has 2 active Regional Admins (primary and backup).");
            }
        }

        targetUser.setStatus(newStatus);
        if (newStatus != UserStatus.ACTIVE) {
            targetUser.setTokenVersion(targetUser.getTokenVersion() + 1);
        }
        userRepository.save(targetUser);

        // Synchronize guide availability and return open cases to district queue when disabled
        if (targetUser.getRole() == Role.HELPER) {
            if (newStatus != UserStatus.ACTIVE) {
                caseDispatchService.releaseOpenCasesForDisabledGuide(targetUser, currentEmail);
            } else {
                guideProfileRepository.findByUserId(targetUser.getId()).ifPresent(gp -> {
                    gp.setAvailable(true);
                    guideProfileRepository.save(gp);
                });
            }
        }

        String actionName = (newStatus == UserStatus.SUSPENDED) ? "USER_SUSPENDED" : "USER_ACTIVATED";
        auditLogService.log(actionName, currentEmail, "Updated status of user " + targetUser.getEmail() + " (" + targetUser.getRole() + ") to " + newStatus);

        return ResponseEntity.ok(Map.of(
            "success", true,
            "message", "User status updated successfully",
            "status", newStatus.name(),
            "userId", targetUser.getId()
        ));
    }

    @PostMapping("/superadmin/audit/trigger")
    public ResponseEntity<?> triggerAuditCheck(Principal principal) {
        String currentEmail = principal != null ? principal.getName() : "superadmin@gmail.com";
        User currentUser = userRepository.findByEmail(currentEmail).orElse(null);
        if (currentUser == null || currentUser.getRole() != Role.SUPER_ADMIN) {
            throw new com.aram.legalaid.exception.ForbiddenException("Super Admin access required");
        }

        auditMonitoringScheduler.runDailyAuditCheck();
        boolean valid = blockchainService.verifyFullChain();
        return ResponseEntity.ok(Map.of("success", true, "status", valid ? "SECURE" : "CORRUPTED"));
    }

    @PostMapping("/superadmin/reports/volunteer-email")
    public ResponseEntity<?> triggerVolunteerReportEmail(Principal principal) {
        String currentEmail = principal != null ? principal.getName() : "superadmin@gmail.com";
        User currentUser = userRepository.findByEmail(currentEmail).orElse(null);
        if (currentUser == null || currentUser.getRole() != Role.SUPER_ADMIN) {
            throw new com.aram.legalaid.exception.ForbiddenException("Super Admin access required");
        }

        int count = auditMonitoringScheduler.runDailyVolunteerReport();
        return ResponseEntity.ok(Map.of("success", true, "recipientsNotified", count));
    }

    @GetMapping("/superadmin/audit/status")
    public ResponseEntity<?> getAuditStatus(Principal principal) {
        String currentEmail = principal != null ? principal.getName() : "superadmin@gmail.com";
        User currentUser = userRepository.findByEmail(currentEmail).orElse(null);
        if (currentUser == null || currentUser.getRole() != Role.SUPER_ADMIN) {
            throw new com.aram.legalaid.exception.ForbiddenException("Super Admin access required");
        }

        boolean valid = blockchainService.verifyFullChain();
        return ResponseEntity.ok(Map.of("valid", valid));
    }

    @GetMapping({"/superadmin/statewide-analytics", "/statewide-analytics"})
    public ResponseEntity<Map<String, Object>> getStatewideAnalytics(
            @RequestParam(required = false, defaultValue = "all") String timeRange,
            @RequestParam(required = false, defaultValue = "ALL") String district,
            Principal principal
    ) {
        User currentUser = requireCurrentUser(principal);
        if (!isSuperAdminUser(currentUser)) {
            throw new com.aram.legalaid.exception.ForbiddenException("Super Admin access required");
        }
        return ResponseEntity.ok(statewideAnalyticsService.getStatewideAnalytics(timeRange, district));
    }

    @GetMapping("/superadmin/telemetry/stats")
    public ResponseEntity<Map<String, Object>> getAiTelemetryStats(Principal principal) {
        User currentUser = requireCurrentUser(principal);
        if (!isSuperAdminUser(currentUser)) {
            throw new com.aram.legalaid.exception.ForbiddenException("Super Admin access required");
        }
        return ResponseEntity.ok(aiClientService.getTelemetryStats());
    }

    /**
     * District Admin attention queue: unassigned, declined, timed-out, or overdue cases.
     * Scoped strictly to the logged-in admin's district (never returns cross-district cases).
     */
    @GetMapping("/queue/attention")
    public ResponseEntity<List<Map<String, Object>>> getAttentionQueue(Principal principal) {
        User admin = requireCurrentUser(principal);
        boolean isSuper = isSuperAdminUser(admin);
        List<Complaint> all = (isSuper || admin.getDistrict() == null || "GLOBAL".equalsIgnoreCase(admin.getDistrict()))
                ? complaintRepository.findAllByOrderByCreatedAtDesc()
                : complaintRepository.findByDistrictOrderByCreatedAtDesc(admin.getDistrict());

        java.time.LocalDateTime now = java.time.LocalDateTime.now();
        List<Map<String, Object>> queue = new java.util.ArrayList<>();
        for (Complaint c : all) {
            if (c.getStatus() == ComplaintStatus.RESOLVED || c.getStatus() == ComplaintStatus.CLOSED
                    || c.getStatus() == ComplaintStatus.CLOSED_BY_USER || c.getStatus() == ComplaintStatus.DELETED
                    || c.getStatus() == ComplaintStatus.REJECTED) {
                continue;
            }
            boolean unassigned = c.getAssignedHelper() == null;
            boolean pendingExpired = com.aram.legalaid.service.CaseDispatchService.STATUS_PENDING_ACCEPTANCE.equalsIgnoreCase(c.getAssignmentStatus())
                    && c.getAssignmentExpiresAt() != null && c.getAssignmentExpiresAt().isBefore(now);
            boolean returned = com.aram.legalaid.service.CaseDispatchService.STATUS_DECLINED.equalsIgnoreCase(c.getAssignmentStatus())
                    || com.aram.legalaid.service.CaseDispatchService.STATUS_TIMED_OUT.equalsIgnoreCase(c.getAssignmentStatus());
            boolean overdue = c.getCreatedAt() != null && c.getCreatedAt().isBefore(now.minusHours(48)) && c.getStatus() != ComplaintStatus.IN_PROGRESS;

            if (unassigned || pendingExpired || returned || overdue) {
                Map<String, Object> item = new java.util.LinkedHashMap<>();
                item.put("id", c.getId());
                item.put("complaintCustomId", c.getComplaintCustomId());
                item.put("category", c.getCategory() != null ? c.getCategory().name() : "GENERAL_LEGAL_AID");
                item.put("district", c.getDistrict());
                item.put("language", c.getLanguage());
                item.put("priority", c.getPriority() != null ? c.getPriority().name() : "MEDIUM");
                item.put("status", c.getStatus().name());
                item.put("canonicalStage", caseDispatchService.resolveCanonicalStage(c));
                item.put("assignmentStatus", c.getAssignmentStatus());
                item.put("declineReason", isSuper ? null : c.getDeclineReason());
                item.put("assignmentExpiresAt", c.getAssignmentExpiresAt());
                item.put("createdAt", c.getCreatedAt());
                // Super Admin sees queue counts/metadata only — no routine access to citizen case text
                if (!isSuper) {
                    item.put("title", c.getTitle());
                }
                queue.add(item);
            }
        }
        return ResponseEntity.ok(queue);
    }

    /**
     * Super Admin attention queue: districts with no active District Admin or no available verified guide.
     * Contains operational counts only — never citizen case text or personal identifiers.
     */
    @GetMapping("/superadmin/attention")
    public ResponseEntity<List<Map<String, Object>>> getSuperAdminAttention(Principal principal) {
        User currentUser = requireCurrentUser(principal);
        if (!isSuperAdminUser(currentUser)) {
            throw new com.aram.legalaid.exception.ForbiddenException("Super Admin access required");
        }
        java.util.Set<String> districts = new java.util.TreeSet<>(String.CASE_INSENSITIVE_ORDER);
        complaintRepository.findAll().forEach(c -> {
            if (c.getDistrict() != null && !c.getDistrict().isBlank()) districts.add(c.getDistrict());
        });
        userRepository.findByRole(Role.ADMIN).forEach(u -> {
            if (u.getDistrict() != null && !u.getDistrict().isBlank() && !"GLOBAL".equalsIgnoreCase(u.getDistrict())) {
                districts.add(u.getDistrict());
            }
        });

        List<Map<String, Object>> alerts = new java.util.ArrayList<>();
        for (String dist : districts) {
            long activeAdmins = userRepository.findByRoleAndDistrict(Role.ADMIN, dist).stream()
                    .filter(u -> u.getStatus() == UserStatus.ACTIVE)
                    .count();
            long availableGuides = userRepository.findByRoleAndDistrict(Role.HELPER, dist).stream()
                    .filter(u -> u.getStatus() == UserStatus.ACTIVE && u.isHelperVerified()
                            && "AVAILABLE".equalsIgnoreCase(u.getAvailabilityStatus()))
                    .count();
            long unassignedOpen = complaintRepository.findByDistrictOrderByCreatedAtDesc(dist).stream()
                    .filter(c -> c.getAssignedHelper() == null
                            && c.getStatus() != ComplaintStatus.RESOLVED
                            && c.getStatus() != ComplaintStatus.CLOSED
                            && c.getStatus() != ComplaintStatus.CLOSED_BY_USER
                            && c.getStatus() != ComplaintStatus.DELETED
                            && c.getStatus() != ComplaintStatus.REJECTED)
                    .count();

            if (activeAdmins == 0 || availableGuides == 0 || unassignedOpen > 0) {
                Map<String, Object> row = new java.util.LinkedHashMap<>();
                row.put("district", dist);
                row.put("activeAdmins", activeAdmins);
                row.put("availableGuides", availableGuides);
                row.put("unassignedOpenCases", unassignedOpen);
                row.put("needsAdmin", activeAdmins == 0);
                row.put("needsGuides", availableGuides == 0);
                alerts.add(row);
            }
        }
        return ResponseEntity.ok(alerts);
    }
}
