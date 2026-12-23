package com.aram.legalaid;

import com.aram.legalaid.config.ProductionSecurityGuard;
import com.aram.legalaid.enums.ComplaintCategory;
import com.aram.legalaid.enums.ComplaintStatus;
import com.aram.legalaid.enums.PriorityLevel;
import com.aram.legalaid.enums.Role;
import com.aram.legalaid.exception.BadRequestException;
import com.aram.legalaid.exception.ForbiddenException;
import com.aram.legalaid.model.AIResult;
import com.aram.legalaid.model.Complaint;
import com.aram.legalaid.repository.AIResultRepository;
import com.aram.legalaid.repository.ComplaintRepository;
import com.aram.legalaid.service.AuditLogService;
import com.aram.legalaid.service.ComplaintService;
import com.aram.legalaid.service.FallbackAIAnalysisService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.boot.DefaultApplicationArguments;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
public class ClaudeRemediationRegressionTest {

    @Mock private AIResultRepository aiResultRepository;
    @Mock private ComplaintRepository complaintRepository;
    @Mock private AuditLogService auditLogService;

    @Test
    void fallbackPriorityDoesNotTriggerCriticalOnHarmlessSubstrings() {
        FallbackAIAnalysisService svc = new FallbackAIAnalysisService(aiResultRepository, complaintRepository, auditLogService);
        when(aiResultRepository.findByComplaint(any())).thenReturn(Optional.empty());
        when(aiResultRepository.save(any())).thenAnswer(i -> i.getArgument(0));
        when(complaintRepository.save(any())).thenAnswer(i -> i.getArgument(0));

        for (String harmless : new String[]{
                "The diesel pump refund is pending",
                "My studies scholarship was delayed",
                "Skill training invoice issue",
                "Grape harvest delivery damaged"
        }) {
            Complaint c = new Complaint();
            c.setId(1L);
            c.setDescription(harmless);
            AIResult res = svc.analyzeAndSave(c);
            assertNotEquals(PriorityLevel.CRITICAL, res.getPriority(), "False CRITICAL for: " + harmless);
        }
    }

    @Test
    void fallbackPriorityEscalatesDomesticAbuse() {
        FallbackAIAnalysisService svc = new FallbackAIAnalysisService(aiResultRepository, complaintRepository, auditLogService);
        when(aiResultRepository.findByComplaint(any())).thenReturn(Optional.empty());
        when(aiResultRepository.save(any())).thenAnswer(i -> i.getArgument(0));
        when(complaintRepository.save(any())).thenAnswer(i -> i.getArgument(0));

        Complaint c = new Complaint();
        c.setId(2L);
        c.setDescription("He beats me daily at home");
        c.setSensitive(true);
        AIResult res = svc.analyzeAndSave(c);
        assertTrue(res.getPriority() == PriorityLevel.HIGH || res.getPriority() == PriorityLevel.CRITICAL);
    }

    @Test
    void lifecycleBlocksDirectJumpFromSubmittedToResolved() throws Exception {
        ComplaintService svc = new ComplaintService(null, null, null, null, null, null, null, null, null, null, null, null, null, null, null, null, null, null, null);
        var method = ComplaintService.class.getDeclaredMethod("validateTransition", ComplaintStatus.class, ComplaintStatus.class, Role.class);
        method.setAccessible(true);

        var ex1 = assertThrows(Exception.class, () -> method.invoke(svc, ComplaintStatus.SUBMITTED, ComplaintStatus.RESOLVED, Role.HELPER));
        assertTrue(ex1.getCause() instanceof BadRequestException);

        var ex2 = assertThrows(Exception.class, () -> method.invoke(svc, ComplaintStatus.SUBMITTED, ComplaintStatus.RESOLVED_BY_GUIDE, Role.ADMIN));
        assertTrue(ex2.getCause() instanceof BadRequestException);

        var ex3 = assertThrows(Exception.class, () -> method.invoke(svc, ComplaintStatus.IN_PROGRESS, ComplaintStatus.CLOSED, Role.HELPER));
        assertTrue(ex3.getCause() instanceof ForbiddenException);

        assertDoesNotThrow(() -> method.invoke(svc, ComplaintStatus.IN_PROGRESS, ComplaintStatus.RESOLVED_BY_GUIDE, Role.HELPER));
        assertDoesNotThrow(() -> method.invoke(svc, ComplaintStatus.CLOSED, ComplaintStatus.REOPEN_REQUESTED, Role.ADMIN));
    }

    @Test
    void productionGuardRejectsSeedEnabledInProd() {
        ProductionSecurityGuard guard = new ProductionSecurityGuard();
        ReflectionTestUtils.setField(guard, "datasourceUrl", "jdbc:mysql://db.internal:3306/aram_db");
        ReflectionTestUtils.setField(guard, "datasourceUsername", "aram_user");
        ReflectionTestUtils.setField(guard, "jwtSecret", "A_Very_Strong_Random_JWT_Secret_Over_32_Chars_Long!");
        ReflectionTestUtils.setField(guard, "encryptionKey", "A_Very_Strong_AES_Key_Over_16_Chars!");
        ReflectionTestUtils.setField(guard, "internalToken", "A_Very_Strong_Internal_Token_Over_32_Chars!");
        ReflectionTestUtils.setField(guard, "aiServiceUrl", "http://ai-service:8000");
        ReflectionTestUtils.setField(guard, "seedEnabled", true);

        assertThrows(IllegalStateException.class, () -> guard.run(new DefaultApplicationArguments()));
    }

    @Test
    void productionStartOnEmptyDbCreatesNoDefaultUsers() throws Exception {
        com.aram.legalaid.config.DataInitializer init = new com.aram.legalaid.config.DataInitializer();
        ReflectionTestUtils.setField(init, "activeProfile", "prod");
        ReflectionTestUtils.setField(init, "seedEnabled", false);
        ReflectionTestUtils.setField(init, "jwtSecret", "A_Very_Strong_Random_JWT_Secret_Over_32_Chars_Long!");
        ReflectionTestUtils.setField(init, "superAdminEmail", "");
        ReflectionTestUtils.setField(init, "superAdminEmails", "");
        ReflectionTestUtils.setField(init, "superAdminPassword", "");

        com.aram.legalaid.repository.UserRepository userRepo = org.mockito.Mockito.mock(com.aram.legalaid.repository.UserRepository.class);
        com.aram.legalaid.repository.AuthorityRepository authRepo = org.mockito.Mockito.mock(com.aram.legalaid.repository.AuthorityRepository.class);
        com.aram.legalaid.repository.LegalCategoryRepository catRepo = org.mockito.Mockito.mock(com.aram.legalaid.repository.LegalCategoryRepository.class);
        com.aram.legalaid.repository.LegalProblemTemplateRepository tplRepo = org.mockito.Mockito.mock(com.aram.legalaid.repository.LegalProblemTemplateRepository.class);
        com.aram.legalaid.repository.AuthorityOfficeRepository officeRepo = org.mockito.Mockito.mock(com.aram.legalaid.repository.AuthorityOfficeRepository.class);
        com.aram.legalaid.repository.CostEstimateRuleRepository costRepo = org.mockito.Mockito.mock(com.aram.legalaid.repository.CostEstimateRuleRepository.class);
        when(authRepo.count()).thenReturn(1L);
        when(officeRepo.count()).thenReturn(1L);
        when(costRepo.count()).thenReturn(1L);
        when(tplRepo.count()).thenReturn(1L);

        var runner = init.seed(userRepo, authRepo, catRepo, tplRepo, null, null, null, null, officeRepo, costRepo, null, null, null, null, null);
        runner.run();

        org.mockito.Mockito.verify(userRepo, org.mockito.Mockito.never()).save(any());
    }
}
