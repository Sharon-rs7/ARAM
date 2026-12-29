package com.aram.legalaid.controller;

import com.aram.legalaid.dto.ComplaintResponse;
import com.aram.legalaid.dto.StatusUpdateRequest;
import com.aram.legalaid.dto.UserResponse;
import com.aram.legalaid.dto.UserUpdateRequest;
import com.aram.legalaid.enums.Role;
import com.aram.legalaid.exception.ForbiddenException;
import com.aram.legalaid.model.Complaint;
import com.aram.legalaid.model.User;
import com.aram.legalaid.repository.ComplaintRepository;
import com.aram.legalaid.repository.AIResultRepository;
import com.aram.legalaid.repository.UserRepository;
import com.aram.legalaid.service.ComplaintService;
import com.aram.legalaid.service.MapperService;
import com.aram.legalaid.service.UserService;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;

@RestController
@RequestMapping("/api/helper")
public class HelperController {
    private final UserService userService;
    private final MapperService mapperService;
    private final ComplaintRepository complaintRepository;
    private final AIResultRepository aiResultRepository;
    private final ComplaintService complaintService;
    private final UserRepository userRepository;

    private final com.aram.legalaid.service.LegalGuideLevelService legalGuideLevelService;
    private final com.aram.legalaid.service.CaseCommunicationService caseCommunicationService;
    private final com.aram.legalaid.service.CaseDispatchService caseDispatchService;
    private final com.aram.legalaid.repository.LegalGuideProfileRepository guideProfileRepository;

    public HelperController(
            UserService userService,
            MapperService mapperService,
            ComplaintRepository complaintRepository,
            AIResultRepository aiResultRepository,
            ComplaintService complaintService,
            UserRepository userRepository,
            com.aram.legalaid.service.LegalGuideLevelService legalGuideLevelService,
            com.aram.legalaid.service.CaseCommunicationService caseCommunicationService,
            com.aram.legalaid.service.CaseDispatchService caseDispatchService,
            com.aram.legalaid.repository.LegalGuideProfileRepository guideProfileRepository
    ) {
        this.userService = userService;
        this.mapperService = mapperService;
        this.complaintRepository = complaintRepository;
        this.aiResultRepository = aiResultRepository;
        this.complaintService = complaintService;
        this.userRepository = userRepository;
        this.legalGuideLevelService = legalGuideLevelService;
        this.caseCommunicationService = caseCommunicationService;
        this.caseDispatchService = caseDispatchService;
        this.guideProfileRepository = guideProfileRepository;
    }

    @GetMapping("/profile")
    public ResponseEntity<UserResponse> profile() {
        User user = requireHelper();
        return ResponseEntity.ok(mapperService.toUserResponse(user));
    }

    @PutMapping("/profile")
    public ResponseEntity<UserResponse> updateProfile(@Valid @RequestBody UserUpdateRequest request) {
        requireHelper();
        return ResponseEntity.ok(mapperService.toUserResponse(userService.updateCurrentUser(request)));
    }

    @PostMapping("/profile/avatar")
    public ResponseEntity<UserResponse> avatar(@RequestParam("file") MultipartFile file) {
        requireHelper();
        return ResponseEntity.ok(mapperService.toUserResponse(userService.updateAvatar(file)));
    }

    @GetMapping("/cases")
    public ResponseEntity<List<Object>> cases() {
        User helper = requireHelper();
        return ResponseEntity.ok(complaintRepository.findByAssignedHelperOrderByCreatedAtDesc(helper).stream()
                .<Object>map(c -> caseDispatchService.isPendingAcceptance(c)
                        ? caseDispatchService.toGuidePreview(c)
                        : toResponse(c))
                .toList());
    }

    @GetMapping("/cases/{id}/preview")
    public ResponseEntity<com.aram.legalaid.dto.GuideCasePreviewResponse> casePreview(@PathVariable Long id) {
        User helper = requireHelper();
        Complaint complaint = complaintRepository.findById(id).orElseThrow(() -> new com.aram.legalaid.exception.ResourceNotFoundException("Complaint not found"));
        if (complaint.getAssignedHelper() == null || !complaint.getAssignedHelper().getId().equals(helper.getId())) {
            throw new ForbiddenException("You can access assigned cases only");
        }
        return ResponseEntity.ok(caseDispatchService.toGuidePreview(complaint));
    }

    @GetMapping("/cases/{id}")
    public ResponseEntity<Object> caseDetails(@PathVariable Long id) {
        User helper = requireHelper();
        Complaint complaint = complaintRepository.findById(id).orElseThrow(() -> new com.aram.legalaid.exception.ResourceNotFoundException("Complaint not found"));
        if (complaint.getAssignedHelper() == null || !complaint.getAssignedHelper().getId().equals(helper.getId())) {
            throw new ForbiddenException("You can access assigned cases only");
        }
        // Strictly enforce limited preview server-side before acceptance
        if (caseDispatchService.isPendingAcceptance(complaint)) {
            return ResponseEntity.ok(caseDispatchService.toGuidePreview(complaint));
        }
        return ResponseEntity.ok(toResponse(complaint));
    }

    @PostMapping("/cases/{id}/accept")
    public ResponseEntity<ComplaintResponse> acceptCase(@PathVariable Long id) {
        User helper = requireHelper();
        Complaint accepted = caseDispatchService.acceptCase(id, helper);
        return ResponseEntity.ok(toResponse(accepted));
    }

    @PostMapping("/cases/{id}/decline")
    public ResponseEntity<java.util.Map<String, Object>> declineCase(@PathVariable Long id, @RequestBody java.util.Map<String, String> body) {
        User helper = requireHelper();
        String reason = body != null ? body.get("reason") : null;
        Complaint declined = caseDispatchService.declineCase(id, helper, reason);
        return ResponseEntity.ok(java.util.Map.of(
                "success", true,
                "message", "Case declined and returned to the district admin.",
                "complaintId", declined.getId(),
                "assignmentStatus", declined.getAssignmentStatus()
        ));
    }

    @RequestMapping(value = "/cases/{id}/status", method = {RequestMethod.PUT, RequestMethod.PATCH})
    public ResponseEntity<ComplaintResponse> updateStatus(@PathVariable Long id, @Valid @RequestBody StatusUpdateRequest request) {
        User helper = requireHelper();
        Complaint complaint = complaintRepository.findById(id).orElseThrow(() -> new com.aram.legalaid.exception.ResourceNotFoundException("Complaint not found"));
        if (complaint.getAssignedHelper() == null || !complaint.getAssignedHelper().getId().equals(helper.getId())) {
            throw new ForbiddenException("You can access assigned cases only");
        }
        if (caseDispatchService.isPendingAcceptance(complaint)) {
            throw new com.aram.legalaid.exception.BadRequestException("Please accept this case before updating its status.");
        }
        return ResponseEntity.ok(complaintService.updateStatus(id, request));
    }

    @PostMapping("/cases/{id}/acknowledge")
    public ResponseEntity<ComplaintResponse> acknowledgeCase(@PathVariable Long id) {
        User helper = requireHelper();
        caseCommunicationService.acknowledgeComplaint(id, helper);
        Complaint complaint = complaintRepository.findById(id).orElseThrow(() -> new com.aram.legalaid.exception.ResourceNotFoundException("Complaint not found"));
        return ResponseEntity.ok(toResponse(complaint));
    }

    @PostMapping("/cases/{id}/notes")
    public ResponseEntity<ComplaintResponse> addNote(@PathVariable Long id, @RequestBody java.util.Map<String, String> body) {
        User helper = requireHelper();
        Complaint complaint = complaintRepository.findById(id).orElseThrow(() -> new com.aram.legalaid.exception.ResourceNotFoundException("Complaint not found"));
        if (complaint.getAssignedHelper() == null || !complaint.getAssignedHelper().getId().equals(helper.getId())) {
            throw new ForbiddenException("You can add notes to assigned cases only");
        }
        String note = body.get("note");
        if (note != null) {
            complaint.setLegalOpinion(note);
            complaintRepository.save(complaint);
        }
        return ResponseEntity.ok(toResponse(complaint));
    }

    @GetMapping("/dashboard")
    public ResponseEntity<java.util.Map<String, Object>> getDashboard() {
        User helper = requireHelper();
        List<Complaint> cases = complaintRepository.findByAssignedHelperOrderByCreatedAtDesc(helper);

        java.util.Map<String, Object> volunteerInfo = new java.util.HashMap<>();
        volunteerInfo.put("id", helper.getId());
        volunteerInfo.put("name", helper.getName());
        volunteerInfo.put("email", helper.getEmail());
        volunteerInfo.put("role", helper.getRole().name());
        volunteerInfo.put("verified", helper.isHelperVerified());
        volunteerInfo.put("availabilityStatus", helper.getAvailabilityStatus());
        volunteerInfo.put("languages", helper.getLanguagesKnown() != null ? List.of(helper.getLanguagesKnown().split(",")) : List.of("English", "Tamil"));
        volunteerInfo.put("specializations", helper.getSpecialization() != null ? List.of(helper.getSpecialization().split(",")) : List.of("Labour Rights", "General Legal Aid"));
        volunteerInfo.put("currentActiveCases", helper.getCurrentActiveCases());
        volunteerInfo.put("maxActiveCases", helper.getMaxActiveCases());

        long pendingAcceptance = cases.stream().filter(caseDispatchService::isPendingAcceptance).count();
        long assigned = cases.size();
        long pending = cases.stream().filter(c -> "UNDER_REVIEW".equalsIgnoreCase(c.getStatus().name()) || "SUBMITTED".equalsIgnoreCase(c.getStatus().name()) || caseDispatchService.isPendingAcceptance(c)).count();
        long inProgress = cases.stream().filter(c -> "IN_PROGRESS".equalsIgnoreCase(c.getStatus().name()) && !caseDispatchService.isPendingAcceptance(c)).count();
        long resolved = cases.stream().filter(c -> "RESOLVED".equalsIgnoreCase(c.getStatus().name())).count();
        long highPriority = cases.stream().filter(c -> c.getPriority() != null && ("HIGH".equalsIgnoreCase(c.getPriority().name()) || "CRITICAL".equalsIgnoreCase(c.getPriority().name()))).count();
        long womenSensitive = cases.stream().filter(c -> c.isWomenSensitive() || c.isSensitive()).count();

        java.util.Map<String, Object> stats = new java.util.HashMap<>();
        stats.put("assigned", assigned);
        stats.put("pendingAcceptance", pendingAcceptance);
        stats.put("pending", pending);
        stats.put("inProgress", inProgress);
        stats.put("resolved", resolved);
        stats.put("highPriority", highPriority);
        stats.put("womenSensitive", womenSensitive);
        long acknowledgedCount = cases.stream().filter(c -> c.getAcknowledgedAt() != null && c.getCreatedAt() != null).count();
        long avgMinutes = acknowledgedCount > 0
                ? Math.round(cases.stream()
                    .filter(c -> c.getAcknowledgedAt() != null && c.getCreatedAt() != null)
                    .mapToLong(c -> Math.max(1L, java.time.Duration.between(c.getCreatedAt(), c.getAcknowledgedAt()).toMinutes()))
                    .average()
                    .orElse(0.0))
                : 0L;
        stats.put("averageResponseTimeMinutes", avgMinutes);

        java.util.Map<String, Object> activity = new java.util.HashMap<>();
        activity.put("lastLogin", helper.getLastLogin() != null ? helper.getLastLogin().toString() : "N/A");
        activity.put("totalAssignedCases", cases.size());
        activity.put("activeCases", helper.getCurrentActiveCases());
        activity.put("maxActiveCases", helper.getMaxActiveCases());

        java.util.Map<String, Object> response = new java.util.HashMap<>();
        response.put("volunteer", volunteerInfo);
        response.put("stats", stats);
        response.put("activity", activity);
        response.put("pendingRequests", cases.stream()
                .filter(caseDispatchService::isPendingAcceptance)
                .map(caseDispatchService::toGuidePreview)
                .toList());
        response.put("assignedCases", cases.stream()
                .filter(c -> !caseDispatchService.isPendingAcceptance(c))
                .limit(5)
                .map(this::toResponse)
                .toList());

        return ResponseEntity.ok(response);
    }

    @PutMapping("/availability")
    public ResponseEntity<UserResponse> updateAvailability(@RequestBody java.util.Map<String, String> body) {
        User helper = requireHelper();
        String raw = body != null ? body.get("availabilityStatus") : null;
        if (raw == null || raw.isBlank()) {
            throw new com.aram.legalaid.exception.BadRequestException("availabilityStatus is required (AVAILABLE or UNAVAILABLE).");
        }
        String normalized = raw.trim().toUpperCase();
        if (!"AVAILABLE".equals(normalized) && !"UNAVAILABLE".equals(normalized)) {
            throw new com.aram.legalaid.exception.BadRequestException("availabilityStatus must be AVAILABLE or UNAVAILABLE.");
        }
        helper.setAvailabilityStatus(normalized);
        userRepository.save(helper);
        guideProfileRepository.findByUserId(helper.getId()).ifPresent(gp -> {
            gp.setAvailable("AVAILABLE".equals(normalized));
            guideProfileRepository.save(gp);
        });
        return ResponseEntity.ok(mapperService.toUserResponse(helper));
    }

    private User requireHelper() {
        User user = userService.currentUser();
        if (user.getRole() != Role.HELPER) throw new ForbiddenException("Helper role required");
        return user;
    }

    private ComplaintResponse toResponse(Complaint complaint) {
        return mapperService.toComplaintResponse(complaint, aiResultRepository.findByComplaint(complaint).orElse(null));
    }
}
