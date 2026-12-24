package com.aram.legalaid.service;

import com.aram.legalaid.dto.DocumentResponse;
import com.aram.legalaid.dto.DocumentVerificationRequest;
import com.aram.legalaid.dto.AiDocumentVerifyResponse;
import com.aram.legalaid.enums.NotificationType;
import com.aram.legalaid.enums.Role;
import com.aram.legalaid.enums.VerificationStatus;
import com.aram.legalaid.exception.BadRequestException;
import com.aram.legalaid.exception.ForbiddenException;
import com.aram.legalaid.exception.ResourceNotFoundException;
import com.aram.legalaid.model.Complaint;
import com.aram.legalaid.model.UploadedDocument;
import com.aram.legalaid.model.DocumentVerificationResult;
import com.aram.legalaid.model.User;
import com.aram.legalaid.repository.UploadedDocumentRepository;
import com.aram.legalaid.repository.DocumentVerificationResultRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;
import com.fasterxml.jackson.databind.ObjectMapper;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import com.aram.legalaid.util.FileUploadValidator;
import com.aram.legalaid.util.UploadCategory;

@Service
public class DocumentService {
    private static final Set<String> ALLOWED_TYPES = Set.of("application/pdf", "image/jpeg", "image/png", "image/jpg");

    private final UploadedDocumentRepository documentRepository;
    private final DocumentVerificationResultRepository documentVerificationResultRepository;
    private final ComplaintService complaintService;
    private final UserService userService;
    private final MapperService mapperService;
    private final NotificationService notificationService;
    private final MongoLogService mongoLogService;
    private final AIClientService aiClientService;
    private final ObjectMapper objectMapper;
    private final FileUploadValidator fileUploadValidator;

    @Value("${app.upload.dir:uploads}")
    private String uploadDir;

    @Value("${app.upload.max-size-mb:10}")
    private long maxSizeMb;

    private final LegalGuideLevelService levelService;
    private final JobService jobService;

    public DocumentService(
            UploadedDocumentRepository documentRepository,
            DocumentVerificationResultRepository documentVerificationResultRepository,
            ComplaintService complaintService,
            UserService userService,
            MapperService mapperService,
            NotificationService notificationService,
            MongoLogService mongoLogService,
            AIClientService aiClientService,
            LegalGuideLevelService levelService,
            JobService jobService,
            FileUploadValidator fileUploadValidator
    ) {
        this.documentRepository = documentRepository;
        this.documentVerificationResultRepository = documentVerificationResultRepository;
        this.complaintService = complaintService;
        this.userService = userService;
        this.mapperService = mapperService;
        this.notificationService = notificationService;
        this.mongoLogService = mongoLogService;
        this.aiClientService = aiClientService;
        this.levelService = levelService;
        this.jobService = jobService;
        this.fileUploadValidator = fileUploadValidator;
        this.objectMapper = new ObjectMapper();
    }

    @Transactional
    public DocumentResponse upload(Long complaintId, MultipartFile file) {
        String orig = file.getOriginalFilename();
        UploadCategory cat = UploadCategory.DOCUMENT;
        if (orig != null) {
            String lower = orig.toLowerCase();
            if (lower.endsWith(".png") || lower.endsWith(".jpg") || lower.endsWith(".jpeg") || lower.endsWith(".webp")) {
                cat = UploadCategory.IMAGE;
            }
        }
        String safeName = fileUploadValidator.validateAndGenerateSafeName(file, cat);
        String contentType = file.getContentType();
        Complaint complaint = complaintService.findComplaint(complaintId);
        User user = userService.currentUser();
        verifyComplaintReadAccess(complaint, user);

        try (java.io.InputStream in = file.getInputStream()) {
            Path target = fileUploadValidator.getSafeUploadPath(safeName, null);
            Files.createDirectories(target.getParent());
            Files.copy(in, target, StandardCopyOption.REPLACE_EXISTING);

            UploadedDocument document = new UploadedDocument();
            document.setComplaint(complaint);
            document.setFileName(file.getOriginalFilename());
            document.setFileType(contentType);
            document.setFilePath(target.toString());
            document.setVerificationStatus(VerificationStatus.UPLOADED);
            
            UploadedDocument saved = documentRepository.save(document);

            // Execute real AI OCR & Evidence verification and persist directly into database
            try {
                String expectedType = determineExpectedType(saved);
                String catStr = complaint.getCategory() != null ? complaint.getCategory().name() : "GENERAL";
                AiDocumentVerifyResponse aiRes = aiClientService.verifyDocument(file, expectedType, catStr);
                if (aiRes != null) {
                    if (aiRes.documentType() != null) {
                        saved.setPredictedDocumentType(aiRes.documentType());
                    }
                    saved.setVerificationScore(aiRes.verificationScore());
                    if (aiRes.status() != null) {
                        saved.setVerificationStatus(mapStatus(aiRes.status()));
                    }
                    saved = documentRepository.save(saved);

                    DocumentVerificationResult result = new DocumentVerificationResult();
                    result.setDocumentId(saved.getId());
                    result.setComplaintId(complaint.getId());
                    String extracted = aiRes.exactText() != null ? aiRes.exactText() : (aiRes.ocrTextMasked() != null ? aiRes.ocrTextMasked() : "");
                    String masked = (aiRes.ocrTextMasked() != null && !aiRes.ocrTextMasked().isBlank())
                            ? aiRes.ocrTextMasked()
                            : redactPiiText(extracted);
                    result.setOcrText(extracted);
                    result.setMaskedOcrText(masked);
                    result.setOcrConfidence(aiRes.ocrConfidence());
                    result.setImageQualityScore(aiRes.imageQualityScore());
                    result.setDocumentType(aiRes.documentType() != null ? aiRes.documentType() : "Supporting Evidence");
                    result.setDocumentTypeConfidence(aiRes.ocrConfidence());
                    result.setVerificationScore(aiRes.verificationScore());
                    result.setStatus(aiRes.status());
                    result.setEngine(aiRes.engine() != null ? aiRes.engine() : "gemini-vision");
                    result.setModelVersion(aiRes.modelVersion() != null ? aiRes.modelVersion() : "1.0");

                    try {
                        Map<String, Object> fields = aiRes.extractedFields() != null ? new java.util.HashMap<>(aiRes.extractedFields()) : new java.util.HashMap<>();
                        if (aiRes.legalRelevance() != null) {
                            fields.put("legalRelevance", aiRes.legalRelevance());
                        }
                        if (aiRes.evidentiaryStrength() != null) {
                            fields.put("evidentiaryStrength", aiRes.evidentiaryStrength());
                        }
                        if (aiRes.actionableAdvice() != null) {
                            fields.put("actionableAdvice", aiRes.actionableAdvice());
                        }
                        if (aiRes.detectedDates() != null) {
                            fields.put("detectedDates", aiRes.detectedDates());
                        }
                        if (aiRes.detectedReferenceNumbers() != null) {
                            fields.put("detectedReferenceNumbers", aiRes.detectedReferenceNumbers());
                        }
                        if (aiRes.detectedParties() != null) {
                            fields.put("detectedParties", aiRes.detectedParties());
                        }
                        result.setExtractedFieldsJson(objectMapper.writeValueAsString(fields));
                        result.setReasonsJson(objectMapper.writeValueAsString(aiRes.reasons()));
                        result.setErrorsJson(objectMapper.writeValueAsString(aiRes.errors()));
                    } catch (Exception ignored) {}

                    documentVerificationResultRepository.save(result);
                }
            } catch (Exception aiEx) {
                System.err.println("Direct AI verification during upload warning: " + aiEx.getMessage());
            }

            notificationService.create(complaint.getUser(), "Your document was uploaded for case #" + complaint.getId() + ".", NotificationType.IN_APP);
            return mapperService.toDocumentResponse(saved);
        } catch (IOException ex) {
            throw new BadRequestException("Unable to store file: " + ex.getMessage());
        }
    }

    private void verifyComplaintReadAccess(Complaint complaint, User user) {
        if (user.getRole() == Role.SUPER_ADMIN) {
            return;
        }
        if (user.getRole() == Role.ADMIN) {
            if (user.getDistrict() != null && !"GLOBAL".equalsIgnoreCase(user.getDistrict())
                    && (complaint.getDistrict() == null || !user.getDistrict().equalsIgnoreCase(complaint.getDistrict()))) {
                throw new ForbiddenException("You cannot access documents outside your assigned district");
            }
            return;
        }
        if (user.getRole() == Role.HELPER) {
            if (complaint.getAssignedHelper() == null || !complaint.getAssignedHelper().getId().equals(user.getId())) {
                throw new ForbiddenException("You are not the assigned helper for this complaint");
            }
            return;
        }
        if (complaint.getUser() == null || !complaint.getUser().getId().equals(user.getId())) {
            throw new ForbiddenException("You cannot view documents for this complaint");
        }
    }

    private String redactPiiText(String text) {
        if (text == null || text.isEmpty()) return "";
        String masked = text.replaceAll("\\b\\d{4}[\\s-]?\\d{4}[\\s-]?\\d{4}\\b", "XXXX-XXXX-XXXX");
        masked = masked.replaceAll("(?<!\\d)(?:\\+91[\\s-]?)?[6-9]\\d{9}(?!\\d)", "XXXXXXXXXX");
        masked = masked.replaceAll("\\b[\\w.-]+@[\\w.-]+\\.\\w+\\b", "XXXX@XXXX.COM");
        masked = masked.replaceAll("\\b[A-Z]{5}[0-9]{4}[A-Z]\\b", "XXXXX0000X");
        masked = masked.replaceAll("\\b\\d{9,18}\\b", "XXXXXXXXXXXX");
        return masked;
    }

    @Transactional
    public DocumentResponse ocrVerify(Long documentId) {
        UploadedDocument document = documentRepository.findById(documentId)
                .orElseThrow(() -> new ResourceNotFoundException("Document not found"));
        User user = userService.currentUser();
        verifyComplaintReadAccess(document.getComplaint(), user);

        document.setVerificationStatus(VerificationStatus.OCR_PROCESSING);
        UploadedDocument savedDoc = documentRepository.save(document);

        String expectedType = determineExpectedType(savedDoc);
        String categoryStr = savedDoc.getComplaint().getCategory() != null ? savedDoc.getComplaint().getCategory().name() : "GENERAL_LEGAL_AID";

        Long userId = user != null ? user.getId() : null;

        // Serialize requestMetadata JSON
        Map<String, Object> metadata = Map.of(
            "documentId", documentId,
            "expectedDocumentType", expectedType,
            "complaintCategory", categoryStr
        );
        String metadataJson = "";
        try {
            metadataJson = objectMapper.writeValueAsString(metadata);
        } catch (Exception ignored) {}

        // Create job asynchronously
        jobService.createJob(savedDoc.getComplaint().getId(), userId, "OCR", savedDoc.getFilePath(), metadataJson);

        notificationService.create(savedDoc.getComplaint().getUser(), "Your document is being checked. We'll notify you when it's ready.", NotificationType.IN_APP);
        return mapperService.toDocumentResponse(savedDoc);
    }

    @Transactional
    public void completeOcrJob(Long documentId, Map<String, Object> verifyRes) {
        UploadedDocument document = documentRepository.findById(documentId)
                .orElseThrow(() -> new ResourceNotFoundException("Document not found"));

        String predType = (String) verifyRes.getOrDefault("documentType", "General Supporting Document");
        Double score = 0.0;
        if (verifyRes.containsKey("verificationScore")) {
            score = ((Number) verifyRes.get("verificationScore")).doubleValue();
        }
        String statusStr = (String) verifyRes.get("status");
        VerificationStatus status = mapStatus(statusStr);

        document.setPredictedDocumentType(predType);
        document.setVerificationScore(score);
        document.setVerificationStatus(status);
        UploadedDocument saved = documentRepository.save(document);

        DocumentVerificationResult result = documentVerificationResultRepository.findByDocumentId(document.getId())
                .orElse(new DocumentVerificationResult());

        result.setDocumentId(document.getId());
        result.setComplaintId(document.getComplaint().getId());
        String ocrMasked = (String) verifyRes.getOrDefault("ocrTextMasked", "");
        result.setOcrText(ocrMasked);
        result.setMaskedOcrText(ocrMasked);
        
        double ocrConf = 0.0;
        if (verifyRes.containsKey("ocrConfidence")) {
            ocrConf = ((Number) verifyRes.get("ocrConfidence")).doubleValue();
        }
        result.setOcrConfidence(ocrConf);
        
        double quality = 0.0;
        if (verifyRes.containsKey("imageQualityScore")) {
            quality = ((Number) verifyRes.get("imageQualityScore")).doubleValue();
        }
        result.setImageQualityScore(quality);
        result.setDocumentType(predType);
        result.setDocumentTypeConfidence(ocrConf);

        try {
            result.setExtractedFieldsJson(objectMapper.writeValueAsString(verifyRes.get("extractedFields")));
            result.setReasonsJson(objectMapper.writeValueAsString(verifyRes.get("reasons")));
            result.setErrorsJson(objectMapper.writeValueAsString(verifyRes.get("errors")));
        } catch (Exception ignored) {}

        result.setVerificationScore(score);
        result.setStatus(statusStr);
        result.setEngine((String) verifyRes.getOrDefault("engine", "easyocr"));
        result.setModelVersion((String) verifyRes.getOrDefault("modelVersion", "1.0"));

        documentVerificationResultRepository.save(result);

        // Award credit if status is VERIFIED
        if (VerificationStatus.VERIFIED == status && saved.getComplaint().getAssignedHelper() != null) {
            levelService.addCredit(
                saved.getComplaint().getAssignedHelper().getId(),
                saved.getComplaint().getId(),
                "DOCUMENT_VERIFIED",
                5,
                "Verified citizen document",
                1L, // System / Admin ID
                "SYSTEM",
                "SYSTEM"
            );
        }

        notificationService.create(saved.getComplaint().getUser(), "Your document check is complete (" + status.name().replace("_", " ").toLowerCase() + ").", NotificationType.IN_APP);
        mongoLogService.log("document_verification_logs", java.util.Map.of(
                "documentId", saved.getId(),
                "complaintId", saved.getComplaint().getId(),
                "status", saved.getVerificationStatus().name(),
                "predictedType", String.valueOf(saved.getPredictedDocumentType()),
                "score", String.valueOf(saved.getVerificationScore())
        ));
    }

    @Transactional
    public void failOcrJob(Long documentId) {
        UploadedDocument document = documentRepository.findById(documentId).orElse(null);
        if (document != null) {
            document.setVerificationStatus(VerificationStatus.REUPLOAD_REQUIRED);
            documentRepository.save(document);
        }
    }

    private String determineExpectedType(UploadedDocument doc) {
        String filename = doc.getFileName().toLowerCase();
        if (filename.contains("salary") || filename.contains("payslip")) return "Salary Slip";
        if (filename.contains("bank") || filename.contains("statement")) return "Bank Statement";
        if (filename.contains("rent") || filename.contains("agreement")) return "Rent Agreement";
        if (filename.contains("medical")) return "Medical Report";
        if (filename.contains("fir") || filename.contains("police")) return "Police Complaint / FIR Copy";
        if (filename.contains("aadhaar") || filename.contains("id")) return "Aadhaar / ID Proof";
        if (filename.contains("invoice") || filename.contains("bill")) return "Consumer Bill / Invoice";
        if (filename.contains("property")) return "Property Document";
        
        if (doc.getComplaint().getCategory() != null) {
            return switch (doc.getComplaint().getCategory()) {
                case LABOUR_DISPUTE -> "Salary Slip";
                case CONSUMER_COMPLAINT -> "Consumer Bill / Invoice";
                case CYBER_CRIME -> "Bank Statement";
                case PROPERTY_CIVIL_DISPUTE -> "Property Document";
                case WOMEN_SAFETY_DOMESTIC_VIOLENCE -> "Police Complaint / FIR Copy";
                case CRIMINAL_COMPLAINT -> "Police Complaint / FIR Copy";
                default -> "General Supporting Document";
            };
        }
        return "General Supporting Document";
    }

    private VerificationStatus mapStatus(String status) {
        if (status == null) return VerificationStatus.PENDING;
        return switch (status.toUpperCase()) {
            case "VERIFIED" -> VerificationStatus.VERIFIED;
            case "REJECTED" -> VerificationStatus.REJECTED;
            case "REUPLOAD_REQUIRED" -> VerificationStatus.REUPLOAD_REQUIRED;
            case "MANUAL_REVIEW_REQUIRED" -> VerificationStatus.MANUAL_REVIEW_REQUIRED;
            default -> VerificationStatus.PENDING;
        };
    }

    public List<DocumentResponse> byComplaint(Long complaintId) {
        Complaint complaint = complaintService.findComplaint(complaintId);
        User user = userService.currentUser();
        verifyComplaintReadAccess(complaint, user);
        return documentRepository.findByComplaint(complaint).stream().map(mapperService::toDocumentResponse).toList();
    }

    @Transactional
    public DocumentResponse updateVerification(Long documentId, DocumentVerificationRequest request) {
        UploadedDocument document = documentRepository.findById(documentId)
                .orElseThrow(() -> new ResourceNotFoundException("Document not found"));
        User user = userService.currentUser();
        if (user.getRole() != Role.SUPER_ADMIN && user.getRole() != Role.ADMIN && user.getRole() != Role.HELPER) {
            throw new ForbiddenException("Only admin/helper can update document verification");
        }
        verifyComplaintReadAccess(document.getComplaint(), user);
        document.setVerificationStatus(request.verificationStatus());
        document.setPredictedDocumentType(request.predictedDocumentType());
        document.setVerificationScore(request.verificationScore());
        UploadedDocument saved = documentRepository.save(document);
        
        // Award credit if status is VERIFIED
        if (VerificationStatus.VERIFIED == request.verificationStatus() && saved.getComplaint().getAssignedHelper() != null) {
            levelService.addCredit(saved.getComplaint().getAssignedHelper().getId(), saved.getComplaint().getId(), "DOCUMENT_VERIFIED", 5, "Verified citizen document", user.getId(), user.getRole().name(), "SYSTEM");
        }
        
        notificationService.create(saved.getComplaint().getUser(), "Your document status has been updated to: " + saved.getVerificationStatus().name().replace("_", " ").toLowerCase() + ".", NotificationType.IN_APP);
        mongoLogService.log("document_verification_logs", java.util.Map.of(
                "documentId", saved.getId(),
                "complaintId", saved.getComplaint().getId(),
                "status", saved.getVerificationStatus().name(),
                "predictedType", String.valueOf(saved.getPredictedDocumentType()),
                "score", String.valueOf(saved.getVerificationScore())
        ));
        return mapperService.toDocumentResponse(saved);
    }

    public DocumentVerificationResult getVerificationResult(Long documentId) {
        UploadedDocument document = documentRepository.findById(documentId)
                .orElseThrow(() -> new ResourceNotFoundException("Document not found"));
        verifyComplaintReadAccess(document.getComplaint(), userService.currentUser());
        return documentVerificationResultRepository.findByDocumentId(documentId)
                .orElseThrow(() -> new ResourceNotFoundException("Verification result not found for document ID: " + documentId));
    }

    public Path getSecureDocumentPath(Long documentId) {
        UploadedDocument document = documentRepository.findById(documentId)
                .orElseThrow(() -> new ResourceNotFoundException("Document not found"));
        
        Complaint complaint = document.getComplaint();
        User user = userService.currentUser();
        verifyComplaintReadAccess(complaint, user);
        
        Path path = Path.of(document.getFilePath());
        if (!Files.exists(path)) {
            throw new ResourceNotFoundException("Document file not found on disk");
        }
        return path;
    }

    private static class DiskMultipartFile implements org.springframework.web.multipart.MultipartFile {
        private final byte[] content;
        private final String name;
        private final String originalFilename;
        private final String contentType;

        public DiskMultipartFile(byte[] content, String name, String originalFilename, String contentType) {
            this.content = content;
            this.name = name;
            this.originalFilename = originalFilename;
            this.contentType = contentType;
        }

        @Override
        public String getName() { return name; }

        @Override
        public String getOriginalFilename() { return originalFilename; }

        @Override
        public String getContentType() { return contentType; }

        @Override
        public boolean isEmpty() { return content == null || content.length == 0; }

        @Override
        public long getSize() { return content.length; }

        @Override
        public byte[] getBytes() throws IOException { return content; }

        @Override
        public java.io.InputStream getInputStream() throws IOException {
            return new java.io.ByteArrayInputStream(content);
        }

        @Override
        public void transferTo(java.io.File dest) throws IOException, IllegalStateException {
            java.nio.file.Files.write(dest.toPath(), content);
        }
    }
}
