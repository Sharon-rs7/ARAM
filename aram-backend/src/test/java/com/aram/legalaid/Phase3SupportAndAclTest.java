package com.aram.legalaid;

import com.aram.legalaid.enums.ComplaintCategory;
import com.aram.legalaid.enums.ComplaintStatus;
import com.aram.legalaid.enums.PriorityLevel;
import com.aram.legalaid.enums.Role;
import com.aram.legalaid.enums.UserStatus;
import com.aram.legalaid.model.Complaint;
import com.aram.legalaid.model.User;
import com.aram.legalaid.repository.ComplaintRepository;
import com.aram.legalaid.repository.SupportTicketRepository;
import com.aram.legalaid.repository.UserRepository;
import com.aram.legalaid.security.JwtUtil;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
public class Phase3SupportAndAclTest {

    @Autowired private MockMvc mockMvc;
    @Autowired private SupportTicketRepository supportTicketRepository;
    @Autowired private UserRepository userRepository;
    @Autowired private ComplaintRepository complaintRepository;
    @Autowired private PasswordEncoder passwordEncoder;
    @Autowired private JwtUtil jwtUtil;

    private User ensureUser(String email, String mobile, Role role, String district) {
        return userRepository.findByEmail(email).orElseGet(() -> {
            User u = new User();
            u.setName(email);
            u.setEmail(email);
            u.setMobile(mobile);
            u.setRole(role);
            u.setStatus(UserStatus.ACTIVE);
            u.setDistrict(district);
            u.setPasswordHash(passwordEncoder.encode("StrongPass!123"));
            return userRepository.save(u);
        });
    }

    @Test
    void supportFormPersistsToSqlAndProtectsAdminInbox() throws Exception {
        long before = supportTicketRepository.count();

        mockMvc.perform(post("/api/support/contact")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"name\":\"Test Citizen\",\"email\":\"citizen.sup@aram.local\",\"subject\":\"Help\",\"message\":\"Need assistance\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.referenceCode").isNotEmpty());

        assertEquals(before + 1, supportTicketRepository.count());

        // Citizen cannot read admin support inbox
        User citizen = ensureUser("p3.citizen@aram.local", "9444444441", Role.CITIZEN, "Chennai");
        String citizenTok = jwtUtil.generateAccessToken(citizen.getId(), citizen.getEmail(), citizen.getRole(), citizen.getTokenVersion());
        mockMvc.perform(get("/api/support/admin/tickets").header("Authorization", "Bearer " + citizenTok))
                .andExpect(status().isForbidden());

        // Admin can read support inbox
        User admin = ensureUser("p3.admin@aram.local", "9444444442", Role.ADMIN, "GLOBAL");
        String adminTok = jwtUtil.generateAccessToken(admin.getId(), admin.getEmail(), admin.getRole(), admin.getTokenVersion());
        mockMvc.perform(get("/api/support/admin/tickets").header("Authorization", "Bearer " + adminTok))
                .andExpect(status().isOk());
    }

    @Test
    void unauthorizedUsersAndWrongDistrictAdminsAreBlockedFromCaseChat() throws Exception {
        User owner = ensureUser("p3.owner@aram.local", "9444444443", Role.CITIZEN, "Chennai");
        User otherCitizen = ensureUser("p3.other@aram.local", "9444444444", Role.CITIZEN, "Chennai");
        User wrongDistrictAdmin = ensureUser("p3.madurai.admin@aram.local", "9444444445", Role.ADMIN, "Madurai");

        Complaint c = new Complaint();
        c.setUser(owner);
        c.setComplaintCustomId("ARAM-26-TN-CHE-999001");
        c.setTitle("Test ACL Case");
        c.setDescription("Testing chat access control");
        c.setDistrict("Chennai");
        c.setCategory(ComplaintCategory.LABOUR_DISPUTE);
        c.setPriority(PriorityLevel.MEDIUM);
        c.setStatus(ComplaintStatus.SUBMITTED);
        c = complaintRepository.save(c);

        String otherTok = jwtUtil.generateAccessToken(otherCitizen.getId(), otherCitizen.getEmail(), otherCitizen.getRole(), otherCitizen.getTokenVersion());
        String wrongAdminTok = jwtUtil.generateAccessToken(wrongDistrictAdmin.getId(), wrongDistrictAdmin.getEmail(), wrongDistrictAdmin.getRole(), wrongDistrictAdmin.getTokenVersion());

        mockMvc.perform(get("/api/complaints/" + c.getId() + "/messages").header("Authorization", "Bearer " + otherTok))
                .andExpect(status().isForbidden());

        mockMvc.perform(get("/api/complaints/" + c.getId() + "/messages").header("Authorization", "Bearer " + wrongAdminTok))
                .andExpect(status().isForbidden());
    }

    @Test
    void supportTicketRecordsPendingThenFailedOnFailingMailServer() throws Exception {
        // With mail disabled/failing in test profile, emailStatus starts PENDING and transitions to FAILED (never SENT)
        var res = mockMvc.perform(post("/api/support/contact")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"name\":\"Mail Fail Test\",\"email\":\"fail.test@aram.local\",\"subject\":\"Mail Check\",\"message\":\"Testing failure tracking\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.ticketId").isNumber())
                .andReturn();

        Long ticketId = new com.fasterxml.jackson.databind.ObjectMapper()
                .readTree(res.getResponse().getContentAsString())
                .get("ticketId").asLong();

        var saved = supportTicketRepository.findById(ticketId).orElseThrow();
        assertEquals("FAILED", saved.getEmailStatus());

        // Admin can update status and reply
        User admin = ensureUser("p3.admin@aram.local", "9444444442", Role.ADMIN, "GLOBAL");
        String adminTok = jwtUtil.generateAccessToken(admin.getId(), admin.getEmail(), admin.getRole(), admin.getTokenVersion());

        mockMvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch("/api/support/admin/tickets/" + ticketId + "/status")
                .header("Authorization", "Bearer " + adminTok)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"status\":\"IN_PROGRESS\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("IN_PROGRESS"));

        mockMvc.perform(post("/api/support/admin/tickets/" + ticketId + "/reply")
                .header("Authorization", "Bearer " + adminTok)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"reply\":\"We received your ticket and are reviewing it.\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("REPLIED"));
    }
}
