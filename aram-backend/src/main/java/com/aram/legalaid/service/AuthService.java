package com.aram.legalaid.service;

import com.aram.legalaid.dto.*;
import com.aram.legalaid.enums.Role;
import com.aram.legalaid.enums.UserStatus;
import com.aram.legalaid.exception.BadRequestException;
import com.aram.legalaid.model.User;
import com.aram.legalaid.repository.UserRepository;
import com.aram.legalaid.repository.GuideInvitationRepository;
import com.aram.legalaid.model.GuideInvitation;
import com.aram.legalaid.security.JwtUtil;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;

@Service
public class AuthService {
    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtUtil jwtUtil;
    private final MapperService mapperService;
    private final GuideInvitationRepository guideInvitationRepository;
    private final EmailService emailService;

    public AuthService(UserRepository userRepository, PasswordEncoder passwordEncoder, JwtUtil jwtUtil, 
                       MapperService mapperService, GuideInvitationRepository guideInvitationRepository,
                       EmailService emailService) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.jwtUtil = jwtUtil;
        this.mapperService = mapperService;
        this.guideInvitationRepository = guideInvitationRepository;
        this.emailService = emailService;
    }

    @Transactional
    public AuthResponse register(RegisterRequest request) {
        String email = request.email().trim().toLowerCase();
        if (userRepository.existsByEmail(email)) {
            throw new BadRequestException("Email is already registered");
        }
        if (userRepository.existsByMobile(request.mobile())) {
            throw new BadRequestException("Mobile number is already registered");
        }
        Role role = request.role() == null ? Role.CITIZEN : request.role();
        if (role != Role.CITIZEN && role != Role.HELPER) {
            throw new BadRequestException("Public registration is allowed only for Citizen or Legal Guide accounts.");
        }
        User user = new User();
        user.setName(request.name().trim());
        user.setEmail(email);
        user.setMobile(request.mobile());
        user.setPasswordHash(passwordEncoder.encode(request.password()));
        user.setRole(role);
        user.setStatus(UserStatus.ACTIVE);
        if (role == Role.HELPER) {
            user.setHelperVerified(false);
        }
        user.setGender(request.gender());
        user.setSpecialization(request.specialization());
        if (request.district() != null && !request.district().trim().isEmpty()) {
            user.setDistrict(request.district().trim());
        }
        User saved = userRepository.save(user);
        return issueTokens(saved);
    }

    @Transactional
    public AuthResponse login(LoginRequest request) {
        String username = request.username().trim().toLowerCase();
        User user = userRepository.findByEmail(username)
                .or(() -> userRepository.findByMobile(username))
                .orElseThrow(() -> new BadCredentialsException("Invalid username or password"));
        if (user.getStatus() != UserStatus.ACTIVE) {
            throw new BadRequestException("Account is not active");
        }
        if (!passwordEncoder.matches(request.password(), user.getPasswordHash())) {
            throw new BadCredentialsException("Invalid username or password");
        }
        user.setLastLogin(LocalDateTime.now());
        userRepository.save(user);
        return issueTokens(user);
    }

    @org.springframework.beans.factory.annotation.Autowired(required = false)
    private org.springframework.core.env.Environment environment;

    @org.springframework.beans.factory.annotation.Value("${app.google.client-id:}")
    private String googleClientId;

    @Transactional
    public AuthResponse loginWithGoogle(GoogleAuthRequest request) {
        if (request == null) {
            throw new BadRequestException("Google authentication payload is required");
        }
        boolean isProdProfile = environment != null
                && environment.acceptsProfiles(org.springframework.core.env.Profiles.of("prod", "production"));
        if (isProdProfile && (googleClientId == null || googleClientId.isBlank())) {
            throw new BadRequestException("Google Sign-In is disabled until GOOGLE_CLIENT_ID is configured on the server.");
        }
        String rawToken = request.idToken() != null && !request.idToken().isBlank()
                ? request.idToken().trim()
                : (request.credential() != null ? request.credential().trim() : "");
        if (rawToken.isEmpty()) {
            throw new BadRequestException("Verified Google ID token is required for Google Sign-In.");
        }

        String verifiedEmail;
        String verifiedName = null;
        String verifiedPicture = null;
        try {
            org.springframework.http.client.SimpleClientHttpRequestFactory rf =
                    new org.springframework.http.client.SimpleClientHttpRequestFactory();
            rf.setConnectTimeout(5000);
            rf.setReadTimeout(8000);
            org.springframework.web.client.RestTemplate rt = new org.springframework.web.client.RestTemplate(rf);
            @SuppressWarnings("unchecked")
            java.util.Map<String, Object> tokenInfo = rt.getForObject(
                    "https://oauth2.googleapis.com/tokeninfo?id_token={token}",
                    java.util.Map.class,
                    rawToken
            );
            if (tokenInfo == null || tokenInfo.get("email") == null || !"true".equalsIgnoreCase(String.valueOf(tokenInfo.get("email_verified")))) {
                throw new BadCredentialsException("Invalid or unverified Google ID token");
            }
            if (googleClientId != null && !googleClientId.isBlank()) {
                String aud = String.valueOf(tokenInfo.getOrDefault("aud", ""));
                if (!googleClientId.trim().equals(aud)) {
                    throw new BadCredentialsException("Google ID token audience mismatch");
                }
            }
            verifiedEmail = tokenInfo.get("email").toString().trim().toLowerCase();
            if (tokenInfo.get("name") != null) verifiedName = tokenInfo.get("name").toString().trim();
            if (tokenInfo.get("picture") != null) verifiedPicture = tokenInfo.get("picture").toString().trim();
        } catch (BadCredentialsException e) {
            throw e;
        } catch (Exception e) {
            throw new BadCredentialsException("Google ID token verification failed");
        }

        User user = userRepository.findByEmail(verifiedEmail).orElse(null);
        if (user == null) {
            user = new User();
            String name = verifiedName != null && !verifiedName.isEmpty()
                    ? verifiedName
                    : (request.name() != null && !request.name().trim().isEmpty() ? request.name().trim() : verifiedEmail.split("@")[0].replace(".", " "));
            user.setName(name);
            user.setEmail(verifiedEmail);
            java.security.SecureRandom secureRandom = new java.security.SecureRandom();
            String generatedMobile;
            do {
                long randSuffix = 100000000L + (Math.abs(secureRandom.nextLong()) % 899999999L);
                generatedMobile = "9" + randSuffix;
            } while (userRepository.existsByMobile(generatedMobile));
            user.setMobile(generatedMobile);
            user.setPasswordHash(passwordEncoder.encode(java.util.UUID.randomUUID().toString()));
            user.setRole(Role.CITIZEN);
            user.setStatus(UserStatus.ACTIVE);
            user.setEmailVerified(true);

            String district = (request.district() != null && !request.district().trim().isEmpty())
                    ? request.district().trim()
                    : "Chennai";
            user.setDistrict(district);
            user.setState("Tamil Nadu");
            user.setProfileCompleted(true);
            user.setProfileCompletionPercentage(100);
            if (verifiedPicture != null && !verifiedPicture.isEmpty()) {
                user.setAvatarUrl(verifiedPicture);
            }
            user = userRepository.save(user);
        } else {
            if (user.getStatus() != UserStatus.ACTIVE) {
                throw new BadRequestException("Account is not active");
            }
            user.setEmailVerified(true);
            if (verifiedPicture != null && !verifiedPicture.isEmpty() && (user.getAvatarUrl() == null || user.getAvatarUrl().isEmpty())) {
                user.setAvatarUrl(verifiedPicture);
            }
        }

        user.setLastLogin(LocalDateTime.now());
        user = userRepository.save(user);
        return issueTokens(user);
    }

    public AuthResponse refresh(String refreshToken) {
        if (refreshToken == null || refreshToken.isBlank()) {
            throw new BadRequestException("Refresh token is required");
        }
        if (!"refresh".equals(jwtUtil.extractTokenType(refreshToken))) {
            throw new BadRequestException("Invalid refresh token");
        }
        String email = jwtUtil.extractUsername(refreshToken);
        User user = userRepository.findByEmail(email).orElseThrow(() -> new BadRequestException("Invalid refresh token"));
        if (user.getStatus() != UserStatus.ACTIVE) {
            throw new BadRequestException("Account is not active");
        }
        if (!jwtUtil.isTokenValid(refreshToken, email) || jwtUtil.extractTokenVersion(refreshToken) != user.getTokenVersion()) {
            throw new BadRequestException("Expired or revoked refresh token");
        }
        return issueTokens(user);
    }

    @Transactional
    public AuthMessageResponse acceptInvitation(AcceptInvitationRequest request) {
        GuideInvitation invitation = guideInvitationRepository.findByToken(request.token())
                .orElseThrow(() -> new BadRequestException("Invalid or expired invitation token"));
        
        if (invitation.isUsed()) {
            throw new BadRequestException("This invitation token has already been used");
        }
        
        if (LocalDateTime.now().isAfter(invitation.getExpiryTime())) {
            throw new BadRequestException("This invitation link has expired");
        }
        
        User user = userRepository.findByEmail(invitation.getEmail().toLowerCase())
                .orElseThrow(() -> new BadRequestException("User profile not found for invitation"));
        
        String roleName = "Legal Guide";
        if (user.getRole() == Role.ADMIN) {
            roleName = "Regional Administrator";
            // Check if there is already another active admin for this district
            List<User> activeAdmins = userRepository.findByRoleAndDistrict(Role.ADMIN, user.getDistrict());
            boolean hasActiveAdmin = activeAdmins.stream()
                    .anyMatch(u -> u.getStatus() == UserStatus.ACTIVE && !u.getId().equals(user.getId()));
            if (hasActiveAdmin) {
                throw new BadRequestException("This district already has an active Regional Admin.");
            }
        }

        user.setPasswordHash(passwordEncoder.encode(request.password()));
        user.setStatus(UserStatus.ACTIVE);
        user.setForcePasswordChange(false);
        userRepository.save(user);
        
        invitation.setUsed(true);
        guideInvitationRepository.save(invitation);

        try {
            emailService.sendAccountActivatedEmail(user.getEmail(), user.getName(), roleName);
        } catch (Exception e) {
            System.err.println("Failed to send activation email: " + e.getMessage());
        }
        
        return new AuthMessageResponse("Invitation accepted. Account activated successfully.", true);
    }

    private AuthResponse issueTokens(User user) {
        String access = jwtUtil.generateAccessToken(user.getId(), user.getEmail(), user.getRole(), user.getTokenVersion());
        String refresh = jwtUtil.generateRefreshToken(user.getId(), user.getEmail(), user.getRole(), user.getTokenVersion());
        return new AuthResponse(access, refresh, "Bearer", jwtUtil.getAccessTokenExpiryMinutes(), mapperService.toUserResponse(user));
    }
}
