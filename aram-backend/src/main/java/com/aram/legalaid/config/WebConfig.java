package com.aram.legalaid.config;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.ResourceHandlerRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

import java.nio.file.Path;

@Configuration
public class WebConfig implements WebMvcConfigurer {
    @Value("${app.upload.dir:uploads}")
    private String uploadDir;

    @Override
    public void addResourceHandlers(ResourceHandlerRegistry registry) {
        // Expose only user profile avatars publicly; complaint documents & voice recordings require authenticated download endpoints.
        String profileLocation = Path.of(uploadDir, "profile").toAbsolutePath().toUri().toString();
        if (!profileLocation.endsWith("/")) {
            profileLocation = profileLocation + "/";
        }
        registry.addResourceHandler("/uploads/profile/**").addResourceLocations(profileLocation);
    }
}
