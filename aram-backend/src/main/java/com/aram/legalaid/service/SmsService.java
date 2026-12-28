package com.aram.legalaid.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.env.Environment;
import org.springframework.core.env.Profiles;
import org.springframework.http.*;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Service;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;
import org.springframework.web.client.RestTemplate;

import java.io.File;
import java.io.FileWriter;
import java.io.PrintWriter;
import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;

@Service
public class SmsService {

    private static final Logger log = LoggerFactory.getLogger(SmsService.class);
    private static final Pattern INDIAN_MOBILE_PATTERN = Pattern.compile("^[6-9]\\d{9}$");
    private final ObjectMapper objectMapper = new ObjectMapper();
    private final RestTemplate restTemplate;

    @Autowired(required = false)
    private Environment environment;

    @Value("${app.sms.provider:MOCK}")
    private String smsProvider;

    @Value("${sms.gateway.api-key:}")
    private String apiKey;

    @Value("${sms.gateway.sender-id:ARAMTN}")
    private String senderId;

    @Value("${app.sms.twilio.account-sid:}")
    private String twilioAccountSid;

    @Value("${app.sms.twilio.auth-token:}")
    private String twilioAuthToken;

    @Value("${app.sms.twilio.phone-number:}")
    private String twilioPhoneNumber;

    @Value("${app.sms.msg91.auth-key:}")
    private String msg91AuthKey;

    @Value("${app.sms.msg91.sender-id:ARAMSMS}")
    private String msg91SenderId;

    @Value("${app.sms.msg91.template-id:}")
    private String msg91TemplateId;

    @Value("${app.frontend.url:http://localhost:5173}")
    private String frontendUrl;

    public SmsService() {
        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(5000);
        factory.setReadTimeout(10000);
        this.restTemplate = new RestTemplate(factory);
    }

    public boolean isValidMobile(String mobile) {
        String clean = normalizeMobile(mobile);
        return clean != null && INDIAN_MOBILE_PATTERN.matcher(clean).matches();
    }

    public String normalizeMobile(String mobile) {
        if (mobile == null) return null;
        String clean = mobile.replaceAll("[^0-9]", "");
        if (clean.startsWith("91") && clean.length() == 12) {
            clean = clean.substring(2);
        } else if (clean.startsWith("0") && clean.length() == 11) {
            clean = clean.substring(1);
        }
        return clean;
    }

    public boolean sendOtp(String mobile, String otp) {
        String normalized = normalizeMobile(mobile);
        if (!isValidMobile(normalized)) {
            log.warn("Invalid mobile number format for SMS OTP: {}", maskMobile(mobile));
            return false;
        }

        String message = "ARAM Security: Your password reset verification OTP is " + otp +
                ". Valid for 5 minutes. Please do not share this code with anyone.";
        return sendSms(normalized, message, "OTP", otp);
    }

    public boolean sendOtpSms(String mobile, String otp) {
        return sendOtp(mobile, otp);
    }

    public boolean sendCaseAlert(String mobile, String caseId, String status) {
        String normalized = normalizeMobile(mobile);
        if (!isValidMobile(normalized)) {
            return false;
        }

        String baseUrl = (frontendUrl != null && !frontendUrl.isBlank()) ? frontendUrl.trim() : "http://localhost:5173";
        if (baseUrl.endsWith("/")) baseUrl = baseUrl.substring(0, baseUrl.length() - 1);

        String message = "ARAM Alert: Update on complaint #" + caseId +
                ". Current Status: " + (status != null ? status.replace("_", " ") : "UPDATED") +
                ". Track online: " + baseUrl + "/track-complaint";
        return sendSms(normalized, message, "CASE_ALERT", null);
    }

    public boolean sendSms(String normalizedMobile, String message, String type) {
        return sendSms(normalizedMobile, message, type, null);
    }

    private boolean isProductionProfile() {
        return environment != null && environment.acceptsProfiles(Profiles.of("prod", "production"));
    }

    private boolean sendSms(String normalizedMobile, String message, String type, String otpValue) {
        if (isSandboxMode()) {
            recordSandboxSms(normalizedMobile, message, type);
            if (isProductionProfile()) {
                log.error("SMS provider is in sandbox/mock mode under production profile; refusing silent success [TYPE={}]", type);
                return false;
            }
            return true;
        }

        String provider = smsProvider != null ? smsProvider.trim().toUpperCase() : "MOCK";
        try {
            if ("TWILIO".equals(provider)) {
                return dispatchViaTwilio(normalizedMobile, message, type);
            }
            if ("MSG91".equals(provider)) {
                return dispatchViaMsg91(normalizedMobile, message, type, otpValue);
            }
            log.error("Unsupported or unconfigured live SMS provider [{}]; refusing silent mock success", provider);
            recordSandboxSms(normalizedMobile, message, type + "_UNCONFIGURED");
            return false;
        } catch (Exception e) {
            log.error("Live SMS dispatch failed via {} to {}: {}", provider, maskMobile(normalizedMobile), e.getMessage());
            recordSandboxSms(normalizedMobile, message, type + "_FALLBACK");
            return false;
        }
    }

    private boolean dispatchViaTwilio(String normalizedMobile, String message, String type) {
        if (twilioAccountSid == null || twilioAccountSid.isBlank()
                || twilioAuthToken == null || twilioAuthToken.isBlank()
                || twilioPhoneNumber == null || twilioPhoneNumber.isBlank()) {
            log.error("Twilio provider selected but TWILIO_ACCOUNT_SID/TWILIO_AUTH_TOKEN/TWILIO_PHONE_NUMBER are missing");
            return false;
        }
        String url = "https://api.twilio.com/2010-04-01/Accounts/" + twilioAccountSid.trim() + "/Messages.json";
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_FORM_URLENCODED);
        headers.setBasicAuth(twilioAccountSid.trim(), twilioAuthToken.trim());

        MultiValueMap<String, String> form = new LinkedMultiValueMap<>();
        form.add("To", "+91" + normalizedMobile);
        form.add("From", twilioPhoneNumber.trim());
        form.add("Body", message);

        ResponseEntity<String> res = restTemplate.postForEntity(url, new HttpEntity<>(form, headers), String.class);
        log.info("Live Twilio SMS dispatched [TYPE={}, STATUS={}]", type, res.getStatusCode());
        return res.getStatusCode().is2xxSuccessful();
    }

    private boolean dispatchViaMsg91(String normalizedMobile, String message, String type, String otpValue) {
        String key = (msg91AuthKey != null && !msg91AuthKey.isBlank()) ? msg91AuthKey.trim() : apiKey;
        if (key == null || key.isBlank()) {
            log.error("MSG91 provider selected but MSG91_AUTH_KEY is missing");
            return false;
        }
        if (msg91TemplateId == null || msg91TemplateId.isBlank()) {
            log.error("MSG91 provider selected but MSG91_TEMPLATE_ID (DLT Flow Template ID) is missing");
            return false;
        }
        String url = "https://control.msg91.com/api/v5/flow/";
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);
        headers.set("authkey", key);

        Map<String, Object> recipient = new HashMap<>();
        recipient.put("mobiles", "91" + normalizedMobile);
        if (otpValue != null) {
            recipient.put("otp", otpValue);
        } else {
            recipient.put("message", message);
        }

        Map<String, Object> payload = new HashMap<>();
        payload.put("template_id", msg91TemplateId.trim());
        payload.put("sender", msg91SenderId != null && !msg91SenderId.isBlank() ? msg91SenderId.trim() : senderId);
        payload.put("short_url", "0");
        payload.put("recipients", List.of(recipient));

        ResponseEntity<String> res = restTemplate.postForEntity(url, new HttpEntity<>(payload, headers), String.class);
        log.info("Live MSG91 SMS dispatched [TYPE={}, STATUS={}]", type, res.getStatusCode());
        return res.getStatusCode().is2xxSuccessful();
    }

    public boolean isSandboxMode() {
        String provider = smsProvider != null ? smsProvider.trim().toUpperCase() : "MOCK";
        if ("TWILIO".equals(provider)) {
            return twilioAccountSid == null || twilioAccountSid.isBlank() || twilioAuthToken == null || twilioAuthToken.isBlank();
        }
        if ("MSG91".equals(provider)) {
            boolean hasMsg91Key = msg91AuthKey != null && !msg91AuthKey.isBlank();
            boolean hasLegacyKey = apiKey != null && !apiKey.isBlank() && !"sandbox".equalsIgnoreCase(apiKey.trim());
            return !hasMsg91Key && !hasLegacyKey;
        }
        return "MOCK".equals(provider) || apiKey == null || apiKey.trim().isEmpty() || "sandbox".equalsIgnoreCase(apiKey.trim());
    }

    private static String maskMobile(String mobile) {
        if (mobile == null || mobile.length() < 4) return "******";
        return "******" + mobile.substring(mobile.length() - 4);
    }

    private static String redactSensitiveOtp(String message) {
        if (message == null) return "";
        return message.replaceAll("\\b(\\d{6})\\b", "******");
    }

    private void recordSandboxSms(String mobile, String message, String type) {
        try {
            File logDir = new File("target/logs");
            if (!logDir.exists()) {
                logDir.mkdirs();
            }

            String masked = maskMobile(mobile);
            String safeMessage = redactSensitiveOtp(message);

            File outboxFile = new File(logDir, "sms_outbox.log");
            try (PrintWriter pw = new PrintWriter(new FileWriter(outboxFile, true))) {
                pw.printf("[%s] TYPE=%s | TO=%s | STATUS=SANDBOX_DISPATCHED | SENDER=%s | MSG=%s%n",
                        LocalDateTime.now(), type, masked, senderId, safeMessage);
            }

            Map<String, Object> record = new HashMap<>();
            record.put("timestamp", LocalDateTime.now().toString());
            record.put("type", type);
            record.put("to", masked);
            record.put("sender", senderId);
            record.put("status", "SANDBOX_DISPATCHED");
            record.put("message", safeMessage);

            File lastSmsFile = new File(logDir, "last_sms.json");
            objectMapper.writerWithDefaultPrettyPrinter().writeValue(lastSmsFile, record);

            log.info("Recorded SMS to sandbox outbox [TYPE={}, TO={}]", type, masked);
        } catch (Exception e) {
            log.warn("Failed to write to SMS sandbox outbox: {}", e.getMessage());
        }
    }
}
