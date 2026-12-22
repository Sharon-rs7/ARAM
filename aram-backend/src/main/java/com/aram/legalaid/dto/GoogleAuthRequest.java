package com.aram.legalaid.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

@JsonIgnoreProperties(ignoreUnknown = true)
public record GoogleAuthRequest(
        String email,
        String name,
        String avatarUrl,
        String googleId,
        String role,
        String district,
        String idToken,
        String credential
) {}
