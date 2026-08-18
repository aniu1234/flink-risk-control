package com.qinyadan.risk.control.config;

import com.qinyadan.risk.control.identity.application.PermissionAuthorizer;
import com.qinyadan.risk.control.identity.infrastructure.PermissionInterceptor;
import com.qinyadan.risk.control.identity.infrastructure.TrustedScopeInterceptor;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

@Configuration
@EnableScheduling
public class RiskflowWebMvcConfiguration implements WebMvcConfigurer {
    private final PermissionAuthorizer permissionAuthorizer;

    public RiskflowWebMvcConfiguration(PermissionAuthorizer permissionAuthorizer) {
        this.permissionAuthorizer = permissionAuthorizer;
    }

    @Override
    public void addInterceptors(InterceptorRegistry registry) {
        registry.addInterceptor(new TrustedScopeInterceptor()).order(0);
        registry.addInterceptor(new PermissionInterceptor(permissionAuthorizer)).order(10);
    }
}
