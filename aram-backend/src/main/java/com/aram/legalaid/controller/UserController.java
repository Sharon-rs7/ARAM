package com.aram.legalaid.controller;

import com.aram.legalaid.dto.ThemePreferenceRequest;
import com.aram.legalaid.dto.UserResponse;
import com.aram.legalaid.dto.UserUpdateRequest;
import com.aram.legalaid.enums.UserStatus;
import com.aram.legalaid.model.User;
import com.aram.legalaid.repository.UserRepository;
import com.aram.legalaid.service.AuditLogService;
import com.aram.legalaid.service.MapperService;
import com.aram.legalaid.service.UserService;
import com.aram.legalaid.exception.BadRequestException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/users")
public class UserController {
    private final UserService userService;
    private final MapperService mapperService;
    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;

    @Autowired(required = false)
    private AuditLogService auditLogService;

    public UserController(UserService userService, MapperService mapperService, UserRepository userRepository, PasswordEncoder passwordEncoder) {
        this.userService = userService;
        this.mapperService = mapperService;
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
    }

    @GetMapping("/me")
    public ResponseEntity<UserResponse> me() {
        return ResponseEntity.ok(mapperService.toUserResponse(userService.currentUser()));
    }

    @PutMapping("/me")
    public ResponseEntity<UserResponse> updateMe(@Valid @RequestBody UserUpdateRequest request) {
        return ResponseEntity.ok(mapperService.toUserResponse(userService.updateCurrentUser(request)));
    }

    @PostMapping("/me/avatar")
    public ResponseEntity<UserResponse> updateAvatar(@RequestParam("file") MultipartFile file) {
        return ResponseEntity.ok(mapperService.toUserResponse(userService.updateAvatar(file)));
    }

    @PutMapping("/me/theme")
    public ResponseEntity<UserResponse> updateTheme(@Valid @RequestBody ThemePreferenceRequest request) {
        return ResponseEntity.ok(mapperService.toUserResponse(userService.updateTheme(request)));
    }

    @PutMapping("/me/password")
    public ResponseEntity<Map<String, Object>> changePassword(@RequestBody Map<String, String> body) {
        User user = userService.currentUser();
        String oldPassword = body.get("oldPassword");
        String newPassword = body.get("newPassword");
        if (oldPassword == null || newPassword == null || newPassword.trim().length() < 8) {
            throw new BadRequestException("Current password and a new password (min 8 characters) are required.");
        }
        if (!passwordEncoder.matches(oldPassword, user.getPasswordHash())) {
            throw new BadRequestException("Current password does not match");
        }
        user.setPasswordHash(passwordEncoder.encode(newPassword));
        user.setForcePasswordChange(false);
        user.setTokenVersion(user.getTokenVersion() + 1);
        userRepository.save(user);
        return ResponseEntity.ok(Map.of("success", true, "message", "Password changed successfully"));
    }

    @PostMapping("/me/2fa/enable")
    public ResponseEntity<Map<String, Object>> enable2fa() {
        User user = userService.currentUser();
        user.setTwoFactorEnabled(true);
        userRepository.save(user);
        if (auditLogService != null) {
            auditLogService.log("2FA_ENABLED", user.getEmail(), "User enabled Two-Factor Authentication preference.");
        }
        return ResponseEntity.ok(Map.of("success", true, "enabled", true, "message", "2FA has been enabled"));
    }

    @PostMapping("/me/2fa/disable")
    public ResponseEntity<Map<String, Object>> disable2fa() {
        User user = userService.currentUser();
        user.setTwoFactorEnabled(false);
        userRepository.save(user);
        if (auditLogService != null) {
            auditLogService.log("2FA_DISABLED", user.getEmail(), "User disabled Two-Factor Authentication preference.");
        }
        return ResponseEntity.ok(Map.of("success", true, "enabled", false, "message", "2FA has been disabled"));
    }

    @GetMapping("/me/devices")
    public ResponseEntity<List<Map<String, Object>>> getDevices(HttpServletRequest request) {
        User user = userService.currentUser();
        String userAgent = request != null ? request.getHeader("User-Agent") : null;
        String forwardedIp = request != null ? request.getHeader("X-Forwarded-For") : null;
        String clientIp = (forwardedIp != null && !forwardedIp.isBlank())
                ? forwardedIp.split(",")[0].trim()
                : (request != null ? request.getRemoteAddr() : "unknown");

        return ResponseEntity.ok(List.of(
                Map.of(
                        "deviceName", detectDeviceLabel(userAgent) + " (Current Session)",
                        "browser", detectBrowserLabel(userAgent),
                        "lastLogin", user.getLastLogin() != null ? user.getLastLogin() : LocalDateTime.now(),
                        "ipAddress", clientIp,
                        "tokenVersion", user.getTokenVersion(),
                        "current", true
                )
        ));
    }

    private String detectDeviceLabel(String ua) {
        if (ua == null || ua.isBlank()) return "Verified Web Client";
        String lower = ua.toLowerCase();
        if (lower.contains("android")) return "Android Device";
        if (lower.contains("iphone") || lower.contains("ipad")) return "Apple iOS Device";
        if (lower.contains("windows")) return "Windows Workstation";
        if (lower.contains("mac os") || lower.contains("macintosh")) return "macOS Device";
        if (lower.contains("linux")) return "Linux Device";
        return "Web Browser Session";
    }

    private String detectBrowserLabel(String ua) {
        if (ua == null || ua.isBlank()) return "HTTPS Client";
        String lower = ua.toLowerCase();
        if (lower.contains("edg/")) return "Microsoft Edge";
        if (lower.contains("chrome/")) return "Google Chrome";
        if (lower.contains("firefox/")) return "Mozilla Firefox";
        if (lower.contains("safari/") && !lower.contains("chrome/")) return "Apple Safari";
        return "HTTP Client";
    }

    @PostMapping("/me/logout-all")
    public ResponseEntity<Map<String, Object>> logoutAll() {
        User user = userService.currentUser();
        user.setTokenVersion(user.getTokenVersion() + 1);
        userRepository.save(user);
        return ResponseEntity.ok(Map.of("success", true, "message", "Logged out from all devices successfully"));
    }

    @GetMapping("/me/data-report")
    public ResponseEntity<Map<String, Object>> getDataReport() {
        User user = userService.currentUser();
        return ResponseEntity.ok(Map.of(
                "userName", user.getName(),
                "userEmail", user.getEmail(),
                "role", user.getRole(),
                "memberSince", user.getCreatedAt(),
                "status", user.getStatus(),
                "disclaimer", "This data package includes profile and metadata associated with ARAM. Internal audit and case histories are retained for legal record integrity."
        ));
    }

    @PostMapping("/me/delete-request")
    public ResponseEntity<Map<String, Object>> deleteRequest() {
        User user = userService.currentUser();
        user.setStatus(UserStatus.INACTIVE);
        user.setTokenVersion(user.getTokenVersion() + 1);
        userRepository.save(user);
        if (auditLogService != null) {
            auditLogService.log(
                    "ACCOUNT_DELETION_REQUESTED",
                    user.getEmail(),
                    "Account deactivated and active sessions revoked pending legal record retention review."
            );
        }
        return ResponseEntity.ok(Map.of(
                "success", true,
                "status", "DEACTIVATED_PENDING_REVIEW",
                "message", "Your account has been deactivated and sessions signed out pending legal record retention review."
        ));
    }
}
