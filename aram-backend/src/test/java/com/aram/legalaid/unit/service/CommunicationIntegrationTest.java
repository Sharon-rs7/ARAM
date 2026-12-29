package com.aram.legalaid.unit.service;

import com.aram.legalaid.controller.UserController;
import com.aram.legalaid.dto.GoogleAuthRequest;
import com.aram.legalaid.enums.EmailTemplateType;
import com.aram.legalaid.enums.Role;
import com.aram.legalaid.enums.UserStatus;
import com.aram.legalaid.exception.BadRequestException;
import com.aram.legalaid.model.User;
import com.aram.legalaid.repository.UserRepository;
import com.aram.legalaid.security.WebSocketTicketService;
import com.aram.legalaid.service.AuthService;
import com.aram.legalaid.service.EmailTemplateService;
import com.aram.legalaid.service.SmsService;
import com.aram.legalaid.service.UserService;
import com.aram.legalaid.service.WhatsAppService;
import org.junit.jupiter.api.Test;
import org.springframework.mock.env.MockEnvironment;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.web.util.HtmlUtils;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class CommunicationIntegrationTest {

    @Test
    void emailTemplateUsesConfiguredFrontendLinksInsteadOfHash() {
        EmailTemplateService templateService = new EmailTemplateService();
        ReflectionTestUtils.setField(templateService, "frontendUrl", "https://portal.aram.example/");

        String html = templateService.buildEmail(EmailTemplateType.COMPLAINT_SUBMITTED, Map.of(
                "userName", HtmlUtils.htmlEscape("<script>alert(1)</script>"),
                "message", "Complaint registered safely."
        ));

        assertFalse(html.contains("href=\"#\""), "Footer links must not use broken href='#'");
        assertTrue(html.contains("https://portal.aram.example/privacy"));
        assertTrue(html.contains("https://portal.aram.example/terms"));
        assertTrue(html.contains("https://portal.aram.example/about"));
        assertFalse(html.contains("<script>alert(1)</script>"), "User-supplied HTML must be escaped");
        assertTrue(html.contains("&lt;script&gt;alert(1)&lt;/script&gt;"));
    }

    @Test
    void smsServiceNormalizesIndianNumbersMasksOtpAndFailsClosedWhenUnconfiguredLive() {
        SmsService smsService = new SmsService();
        assertTrue(smsService.isValidMobile("+91 9876543210"));
        assertTrue(smsService.isValidMobile("09876543210"));
        assertFalse(smsService.isValidMobile("1234567890"));

        // Sandbox OTP dispatch succeeds outside production profile
        assertTrue(smsService.sendOtp("+919876543210", "482913"));

        // Sandbox mode under production profile must fail closed instead of faking success
        MockEnvironment prodEnv = new MockEnvironment();
        prodEnv.setActiveProfiles("prod");
        ReflectionTestUtils.setField(smsService, "environment", prodEnv);
        assertFalse(smsService.sendOtp("+919876543210", "482913"));
        ReflectionTestUtils.setField(smsService, "environment", null);

        // Live MSG91 without template ID must return false instead of silently faking success
        ReflectionTestUtils.setField(smsService, "smsProvider", "MSG91");
        ReflectionTestUtils.setField(smsService, "msg91AuthKey", "dummy-live-key");
        ReflectionTestUtils.setField(smsService, "msg91TemplateId", "");
        assertFalse(smsService.isSandboxMode());
        assertFalse(smsService.sendCaseAlert("9876543210", "ARAM-2026-000001", "SUBMITTED"));
    }

    @Test
    void whatsAppServiceNormalizesZeroPrefixedMobileAndReportsSandboxCorrectly() {
        WhatsAppService whatsAppService = new WhatsAppService();
        assertTrue(whatsAppService.isSandboxMode());
        String normalized = ReflectionTestUtils.invokeMethod(whatsAppService, "normalizePhoneNumber", "09876543210");
        assertEquals("919876543210", normalized);
        String masked = ReflectionTestUtils.invokeMethod(whatsAppService, "maskPhone", "919876543210");
        assertEquals("******3210", masked);
        String redacted = ReflectionTestUtils.invokeMethod(whatsAppService, "redactSensitiveContent", "Your OTP is 482913");
        assertFalse(redacted.contains("482913"));

        // Sandbox mode under production profile must fail closed instead of faking success
        MockEnvironment prodEnv = new MockEnvironment();
        prodEnv.setActiveProfiles("prod");
        ReflectionTestUtils.setField(whatsAppService, "environment", prodEnv);
        assertFalse(whatsAppService.sendTextMessage("09876543210", "Test status"));
        assertFalse(whatsAppService.sendTemplateMessage("09876543210", "status_update", "en", List.of("ARAM-1")));
        assertFalse(whatsAppService.sendDocumentMessage("09876543210", new byte[]{1, 2}, "test.pdf", "Status"));
    }

    @Test
    void googleLoginRejectsMissingTokenAndUnconfiguredProdClientId() {
        AuthService authService = new AuthService(null, null, null, null, null, null);
        MockEnvironment prodEnv = new MockEnvironment().withProperty("spring.profiles.active", "prod");
        prodEnv.setActiveProfiles("prod");
        ReflectionTestUtils.setField(authService, "environment", prodEnv);
        ReflectionTestUtils.setField(authService, "googleClientId", "");

        BadRequestException ex = assertThrows(BadRequestException.class, () ->
                authService.loginWithGoogle(new GoogleAuthRequest("citizen@gmail.com", "Citizen", "", null, "CITIZEN", "Chennai", "tok", null)));
        assertTrue(ex.getMessage().contains("GOOGLE_CLIENT_ID"));

        MockEnvironment devEnv = new MockEnvironment();
        devEnv.setActiveProfiles("dev");
        ReflectionTestUtils.setField(authService, "environment", devEnv);
        BadRequestException tokenEx = assertThrows(BadRequestException.class, () ->
                authService.loginWithGoogle(new GoogleAuthRequest("citizen@gmail.com", "Citizen", "", null, "CITIZEN", "Chennai", null, null)));
        assertTrue(tokenEx.getMessage().contains("Verified Google ID token"));
    }

    @Test
    void webSocketTicketServiceIsSingleUse() {
        WebSocketTicketService ticketService = new WebSocketTicketService();
        String ticket = ticketService.issueTicket("citizen@example.com", 3);
        assertNotNull(ticket);

        WebSocketTicketService.TicketEntry first = ticketService.consumeTicket(ticket);
        assertNotNull(first);
        assertEquals("citizen@example.com", first.email());
        assertEquals(3, first.tokenVersion());

        assertNull(ticketService.consumeTicket(ticket), "WebSocket ticket must be single-use");
    }

    @Test
    void userControllerReturnsRealRequestDeviceAndDeactivatesOnDelete() {
        UserService userService = mock(UserService.class);
        UserRepository userRepository = mock(UserRepository.class);
        User user = new User();
        user.setEmail("citizen@example.com");
        user.setRole(Role.CITIZEN);
        user.setStatus(UserStatus.ACTIVE);
        user.setTokenVersion(1);
        when(userService.currentUser()).thenReturn(user);

        UserController controller = new UserController(userService, null, userRepository, null);
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.addHeader("User-Agent", "Mozilla/5.0 (Windows NT 10.0) Chrome/130.0.0.0");
        request.addHeader("X-Forwarded-For", "203.0.113.42");

        List<Map<String, Object>> devices = controller.getDevices(request).getBody();
        assertNotNull(devices);
        assertEquals(1, devices.size());
        assertEquals("203.0.113.42", devices.get(0).get("ipAddress"));
        assertFalse("192.168.1.45".equals(devices.get(0).get("ipAddress")));

        Map<String, Object> delRes = controller.deleteRequest().getBody();
        assertNotNull(delRes);
        assertEquals("DEACTIVATED_PENDING_REVIEW", delRes.get("status"));
        assertEquals(UserStatus.INACTIVE, user.getStatus());
        assertEquals(2, user.getTokenVersion());
        verify(userRepository).save(user);
    }

    @Test
    void mapperServiceMasksIdentityForHiddenWomenPrivacyComplaints() {
        com.aram.legalaid.service.BlockchainService blockchainService = mock(com.aram.legalaid.service.BlockchainService.class);
        when(blockchainService.getBlockchainInfo(any())).thenReturn(null);
        com.aram.legalaid.service.MapperService mapper = new com.aram.legalaid.service.MapperService(blockchainService);

        User owner = new User();
        owner.setId(10L);
        owner.setName("Anitha Devi");
        owner.setEmail("anitha@example.com");

        com.aram.legalaid.model.Complaint complaint = new com.aram.legalaid.model.Complaint();
        complaint.setId(50L);
        complaint.setComplaintCustomId("ARAM-26-TN-CHN-000050");
        complaint.setUser(owner);
        complaint.setTitle("Workplace Harassment Support");
        complaint.setDistrict("Chennai");
        complaint.setSensitive(true);
        complaint.setWomenSensitive(true);
        complaint.setPreferredHelperGender(com.aram.legalaid.enums.HelperGender.FEMALE);
        complaint.setIdentityVisibility(com.aram.legalaid.enums.IdentityVisibility.HIDDEN);

        // Viewer is a Legal Guide (non-owner, non-SUPER_ADMIN) -> name MUST be masked
        org.springframework.security.core.context.SecurityContextHolder.getContext().setAuthentication(
                new org.springframework.security.authentication.UsernamePasswordAuthenticationToken(
                        "guide@example.com", "n/a",
                        List.of(new org.springframework.security.core.authority.SimpleGrantedAuthority("ROLE_HELPER"))
                )
        );
        try {
            com.aram.legalaid.dto.ComplaintResponse guideView = mapper.toComplaintResponse(complaint, null);
            assertEquals("Protected Identity", guideView.userName());
            assertTrue(guideView.sensitive());
            assertEquals(com.aram.legalaid.enums.IdentityVisibility.HIDDEN, guideView.identityVisibility());
            assertEquals(com.aram.legalaid.enums.HelperGender.FEMALE, guideView.preferredHelperGender());

            // Viewer is the complaint owner -> sees own real name
            org.springframework.security.core.context.SecurityContextHolder.getContext().setAuthentication(
                    new org.springframework.security.authentication.UsernamePasswordAuthenticationToken(
                            "anitha@example.com", "n/a",
                            List.of(new org.springframework.security.core.authority.SimpleGrantedAuthority("ROLE_CITIZEN"))
                    )
            );
            com.aram.legalaid.dto.ComplaintResponse ownerView = mapper.toComplaintResponse(complaint, null);
            assertEquals("Anitha Devi", ownerView.userName());

            // PARTIAL visibility for Guide shows district label only
            complaint.setIdentityVisibility(com.aram.legalaid.enums.IdentityVisibility.PARTIAL);
            org.springframework.security.core.context.SecurityContextHolder.getContext().setAuthentication(
                    new org.springframework.security.authentication.UsernamePasswordAuthenticationToken(
                            "guide@example.com", "n/a",
                            List.of(new org.springframework.security.core.authority.SimpleGrantedAuthority("ROLE_HELPER"))
                    )
            );
            com.aram.legalaid.dto.ComplaintResponse partialView = mapper.toComplaintResponse(complaint, null);
            assertEquals("Citizen (Chennai)", partialView.userName());
        } finally {
            org.springframework.security.core.context.SecurityContextHolder.clearContext();
        }
    }

    @Test
    void governanceSchedulerIncludesSuperAdminOwnersAndSupportEmail() {
        User sa1 = new User();
        sa1.setEmail("noyalashwin0704@gmail.com");
        sa1.setRole(Role.SUPER_ADMIN);
        User sa2 = new User();
        sa2.setEmail("robertsharon526@gmail.com");
        sa2.setRole(Role.SUPER_ADMIN);

        UserRepository userRepo = mock(UserRepository.class);
        when(userRepo.findByRole(Role.SUPER_ADMIN)).thenReturn(List.of(sa1, sa2));
        when(userRepo.findByRole(Role.HELPER)).thenReturn(List.of());

        com.aram.legalaid.service.BlockchainService bc = mock(com.aram.legalaid.service.BlockchainService.class);
        com.aram.legalaid.service.EmailService emailSvc = mock(com.aram.legalaid.service.EmailService.class);

        com.aram.legalaid.scheduler.AuditMonitoringScheduler scheduler =
                new com.aram.legalaid.scheduler.AuditMonitoringScheduler(bc, emailSvc, userRepo);
        ReflectionTestUtils.setField(scheduler, "supportEmail", "ouraramsupport@gmail.com");

        int notified = scheduler.runDailyVolunteerReport();
        assertEquals(3, notified);
        verify(emailSvc).sendVolunteerReportEmail(eq("noyalashwin0704@gmail.com"), anyString(), anyString(), anyString());
        verify(emailSvc).sendVolunteerReportEmail(eq("robertsharon526@gmail.com"), anyString(), anyString(), anyString());
        verify(emailSvc).sendVolunteerReportEmail(eq("ouraramsupport@gmail.com"), anyString(), anyString(), anyString());
    }
}
