package com.aram.legalaid.security;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.HttpHeaders;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.web.authentication.WebAuthenticationDetailsSource;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;

@Component
public class JwtFilter extends OncePerRequestFilter {
    private final JwtUtil jwtUtil;
    private final CustomUserDetailsService userDetailsService;
    private final com.aram.legalaid.repository.UserRepository userRepository;

    public JwtFilter(JwtUtil jwtUtil, CustomUserDetailsService userDetailsService, com.aram.legalaid.repository.UserRepository userRepository) {
        this.jwtUtil = jwtUtil;
        this.userDetailsService = userDetailsService;
        this.userRepository = userRepository;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain filterChain)
            throws ServletException, IOException {
        String authHeader = request.getHeader(HttpHeaders.AUTHORIZATION);
        if (authHeader == null || !authHeader.startsWith("Bearer ")) {
            filterChain.doFilter(request, response);
            return;
        }
        String token = authHeader.substring(7);
        try {
            if (!"access".equals(jwtUtil.extractTokenType(token))) {
                filterChain.doFilter(request, response);
                return;
            }
            String username = jwtUtil.extractUsername(token);
            if (username != null && SecurityContextHolder.getContext().getAuthentication() == null) {
                UserDetails userDetails = userDetailsService.loadUserByUsername(username);
                if (userDetails.isEnabled() && jwtUtil.isTokenValid(token, userDetails.getUsername())) {
                    int tokenVer = jwtUtil.extractTokenVersion(token);
                    com.aram.legalaid.model.User dbUser = userRepository.findByEmail(username).orElse(null);
                    if (dbUser != null && dbUser.getTokenVersion() == tokenVer) {
                        if (dbUser.isForcePasswordChange()) {
                            String uri = request.getRequestURI();
                            boolean allowedDuringForcedChange = uri.startsWith("/api/auth/")
                                    || "/api/users/me/password".equals(uri)
                                    || "/api/users/me".equals(uri);
                            if (!allowedDuringForcedChange) {
                                response.setStatus(HttpServletResponse.SC_FORBIDDEN);
                                response.setContentType("application/json");
                                response.getWriter().write("{\"error\":\"FORCE_PASSWORD_CHANGE_REQUIRED\",\"message\":\"You must change your temporary password before accessing this resource.\"}");
                                return;
                            }
                        }
                        UsernamePasswordAuthenticationToken authToken = new UsernamePasswordAuthenticationToken(
                                userDetails, null, userDetails.getAuthorities());
                        authToken.setDetails(new WebAuthenticationDetailsSource().buildDetails(request));
                        SecurityContextHolder.getContext().setAuthentication(authToken);
                    }
                }
            }
        } catch (Exception ignored) {
            // Bad/expired JWT leaves request unauthenticated. Spring Security will reject protected endpoints.
        }
        filterChain.doFilter(request, response);
    }
}
