package com.qinyadan.risk.control.config;

import com.qinyadan.risk.control.identity.application.PermissionAuthorizer;
import com.qinyadan.risk.control.identity.infrastructure.PermissionInterceptor;
import com.qinyadan.risk.control.identity.infrastructure.StepUpInterceptor;
import com.qinyadan.risk.control.identity.infrastructure.TrustedScopeInterceptor;
import com.qinyadan.risk.control.platform.application.PlatformPermissionAuthorizer;
import com.qinyadan.risk.control.platform.infrastructure.PlatformPermissionInterceptor;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

@Configuration
@EnableScheduling
public class RiskflowWebMvcConfiguration implements WebMvcConfigurer {
    private final PermissionAuthorizer permissionAuthorizer;
    private final PlatformPermissionAuthorizer platformPermissionAuthorizer;
    private final StepUpInterceptor stepUpInterceptor;

    public RiskflowWebMvcConfiguration(PermissionAuthorizer permissionAuthorizer,
                                       PlatformPermissionAuthorizer platformPermissionAuthorizer,
                                       StepUpInterceptor stepUpInterceptor) {
        this.permissionAuthorizer = permissionAuthorizer;
        this.platformPermissionAuthorizer = platformPermissionAuthorizer;
        this.stepUpInterceptor = stepUpInterceptor;
    }

    @Override
    public void addInterceptors(InterceptorRegistry registry) {
        registry.addInterceptor(new TrustedScopeInterceptor()).order(0);
        registry.addInterceptor(new PlatformPermissionInterceptor(platformPermissionAuthorizer)).order(9);
        registry.addInterceptor(new PermissionInterceptor(permissionAuthorizer)).order(10);
        registry.addInterceptor(stepUpInterceptor).order(20);
    }
}
