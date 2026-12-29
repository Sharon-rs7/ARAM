package com.aram.legalaid;

import com.aram.legalaid.enums.Role;
import com.aram.legalaid.enums.UserStatus;
import com.aram.legalaid.model.User;
import com.aram.legalaid.repository.GuideInvitationRepository;
import com.aram.legalaid.repository.UserRepository;
import com.aram.legalaid.security.JwtUtil;
import com.aram.legalaid.service.EmailService;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
public class GuideOnboardingE2ETest {

    @Autowired private MockMvc mockMvc;
    @Autowired private UserRepository userRepository;
    @Autowired private GuideInvitationRepository invitationRepository;
    @Autowired private PasswordEncoder passwordEncoder;
    @Autowired private JwtUtil jwtUtil;
    @Autowired private ObjectMapper objectMapper;

    @MockBean private EmailService emailService;

    private String ensureAdminToken() {
        String email = "e2e.admin@aram.local";
        User admin = userRepository.findByEmail(email).orElseGet(() -> {
            User u = new User();
            u.setName("E2E Admin");
            u.setEmail(email);
            u.setMobile("9111111111");
            u.setRole(Role.ADMIN);
            u.setStatus(UserStatus.ACTIVE);
            u.setDistrict("GLOBAL");
            u.setPasswordHash(passwordEncoder.encode("StrongAdminPass!1"));
            return userRepository.save(u);
        });
        return jwtUtil.generateAccessToken(admin.getId(), admin.getEmail(), admin.getRole(), admin.getTokenVersion());
    }

    @Test
    void mailNotConfiguredFailsClosedWhenAdminAddsGuide() throws Exception {
        String adminToken = ensureAdminToken();
        when(emailService.isMailConfigured()).thenReturn(false);

        String payload = """
            {
              "name": "No Mail Guide",
              "email": "nomail.guide@aram.local",
              "mobile": "9222222221",
              "district": "Chennai",
              "gender": "FEMALE"
            }
            """;

        mockMvc.perform(post("/api/admin/helpers")
                .header("Authorization", "Bearer " + adminToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(payload))
                .andExpect(status().isServiceUnavailable())
                .andExpect(jsonPath("$.error").value("MAIL_NOT_CONFIGURED"));

        assertFalse(userRepository.existsByEmail("nomail.guide@aram.local"));
    }

    @Test
    void fullGuideOnboardingFlowAdminAddsGuideSetsPasswordLogsInOpensDashboard() throws Exception {
        String adminToken = ensureAdminToken();
        when(emailService.isMailConfigured()).thenReturn(true);

        String guideEmail = "e2e.guide@aram.local";
        String createPayload = """
            {
              "name": "E2E Legal Guide",
              "email": "e2e.guide@aram.local",
              "mobile": "9333333331",
              "district": "Coimbatore",
              "gender": "FEMALE",
              "languagesKnown": "English,Tamil",
              "specializationCategories": "LABOUR_DISPUTE"
            }
            """;

        // 1. Admin creates/invites guide -> receives invitation token & email sent
        MvcResult createRes = mockMvc.perform(post("/api/admin/helpers")
                .header("Authorization", "Bearer " + adminToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(createPayload))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.token").isNotEmpty())
                .andReturn();

        verify(emailService, times(1)).sendGuideInvitationEmail(eq(guideEmail), eq("E2E Legal Guide"), eq("Coimbatore"), anyString());
        JsonNode createJson = objectMapper.readTree(createRes.getResponse().getContentAsString());
        String inviteToken = createJson.get("token").asText();

        // 2. Guide accepts invitation & sets their own password
        String chosenPassword = "GuideSecurePassword!2026";
        String activatePayload = String.format("{\"token\":\"%s\",\"password\":\"%s\"}", inviteToken, chosenPassword);

        mockMvc.perform(post("/api/auth/activate-account")
                .contentType(MediaType.APPLICATION_JSON)
                .content(activatePayload))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true));

        User activated = userRepository.findByEmail(guideEmail).orElseThrow();
        assertEquals(UserStatus.ACTIVE, activated.getStatus());
        assertFalse(activated.isForcePasswordChange());

        // 3. Guide logs in with the new password
        String loginPayload = String.format("{\"email\":\"%s\",\"password\":\"%s\"}", guideEmail, chosenPassword);
        MvcResult loginRes = mockMvc.perform(post("/api/auth/login")
                .contentType(MediaType.APPLICATION_JSON)
                .content(loginPayload))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.accessToken").isNotEmpty())
                .andReturn();

        String guideAccessToken = objectMapper.readTree(loginRes.getResponse().getContentAsString()).get("accessToken").asText();

        // 4. Guide opens their dashboard
        mockMvc.perform(get("/api/helper/dashboard")
                .header("Authorization", "Bearer " + guideAccessToken))
                .andExpect(status().isOk());
    }
}
