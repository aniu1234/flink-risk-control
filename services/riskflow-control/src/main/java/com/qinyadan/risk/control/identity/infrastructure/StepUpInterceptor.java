package com.qinyadan.risk.control.identity.infrastructure;

import com.qinyadan.risk.control.identity.api.RequireStepUp;
import com.qinyadan.risk.control.identity.application.MfaApplicationService;
import com.qinyadan.risk.control.identity.application.StepUpRequiredException;
import com.qinyadan.risk.platform.context.TenantContext;
import com.qinyadan.risk.platform.context.TenantContextHolder;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.core.annotation.AnnotatedElementUtils;
import org.springframework.stereotype.Component;
import org.springframework.web.method.HandlerMethod;
import org.springframework.web.servlet.HandlerInterceptor;

@Component
@RequiredArgsConstructor
public class StepUpInterceptor implements HandlerInterceptor {
    public static final String TOKEN_HEADER = "X-RiskFlow-Step-Up";
    public static final String SESSION_ATTRIBUTE = "riskflow.identitySessionId";
    private final MfaApplicationService mfaApplicationService;

    @Override
    public boolean preHandle(
            HttpServletRequest request, HttpServletResponse response, Object handler) {
        if (!(handler instanceof HandlerMethod method)) return true;
        RequireStepUp requirement =
                AnnotatedElementUtils.findMergedAnnotation(method.getMethod(), RequireStepUp.class);
        if (requirement == null) {
            requirement =
                    AnnotatedElementUtils.findMergedAnnotation(
                            method.getBeanType(), RequireStepUp.class);
        }
        if (requirement == null) return true;
        TenantContext context = TenantContextHolder.get();
        if (context == null)
            throw new StepUpRequiredException(
                    requirement.value(), "authenticated context is required");
        mfaApplicationService.consumeStepUp(
                context,
                (String) request.getAttribute(SESSION_ATTRIBUTE),
                requirement.value(),
                request.getHeader(TOKEN_HEADER));
        return true;
    }
}
