package com.smarthackathon.security;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.smarthackathon.dto.ApiResponse;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.MediaType;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.oauth2.core.OAuth2AuthenticationException;
import org.springframework.security.web.AuthenticationEntryPoint;
import org.springframework.stereotype.Component;

import java.io.IOException;

/**
 * Returns the shared JSON error envelope for unauthenticated requests instead
 * of Spring Security's default HTML form-login redirect or empty 401.
 */
@Component
public class RestAuthenticationEntryPoint implements AuthenticationEntryPoint {

    private final ObjectMapper objectMapper;

    public RestAuthenticationEntryPoint(ObjectMapper objectMapper) {
        this.objectMapper = objectMapper;
    }

    @Override
    public void commence(
            HttpServletRequest request,
            HttpServletResponse response,
            AuthenticationException authException) throws IOException, ServletException {

        String detail = "A valid bearer access token is required";
        String code = "UNAUTHORIZED";

        if (authException instanceof OAuth2AuthenticationException oauthException) {
            code = "INVALID_TOKEN";
            if (oauthException.getError().getDescription() != null) {
                detail = oauthException.getError().getDescription();
            }
        }

        response.setStatus(HttpServletResponse.SC_UNAUTHORIZED);
        response.setContentType(MediaType.APPLICATION_JSON_VALUE);
        response.setCharacterEncoding("UTF-8");
        objectMapper.writeValue(
                response.getOutputStream(),
                ApiResponse.error("Authentication failed", code, detail));
    }
}
