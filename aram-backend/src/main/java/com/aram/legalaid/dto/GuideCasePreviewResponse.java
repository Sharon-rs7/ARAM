package com.aram.legalaid.dto;

import com.aram.legalaid.enums.ComplaintCategory;
import com.aram.legalaid.enums.PriorityLevel;
import java.time.LocalDateTime;

/**
 * Redacted pre-acceptance preview shown to a Legal Guide before accepting a case.
 * Intentionally excludes citizen name, citizen ID, title, description, original/translated text,
 * phone numbers, and AI text summaries.
 */
public record GuideCasePreviewResponse(
        Long id,
        String complaintCustomId,
        ComplaintCategory category,
        String categoryLabel,
        String district,
        String language,
        PriorityLevel priority,
        boolean sensitive,
        String assignmentStatus,
        String canonicalStage,
        LocalDateTime assignedAt,
        LocalDateTime assignmentExpiresAt,
        boolean accepted,
        boolean previewOnly
) {}
