package com.nedkuj.pathwise.agent;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.util.Map;
import org.springframework.stereotype.Component;
import org.springframework.web.method.HandlerMethod;
import org.springframework.web.servlet.HandlerInterceptor;
import org.springframework.web.servlet.HandlerMapping;

/** Applies {@link CoachRateLimiter} to every handler method marked {@link CoachRateLimited}. */
@Component
class CoachRateLimitInterceptor implements HandlerInterceptor {

    private final CoachRateLimiter limiter;

    CoachRateLimitInterceptor(CoachRateLimiter limiter) {
        this.limiter = limiter;
    }

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) {
        if (handler instanceof HandlerMethod method && method.hasMethodAnnotation(CoachRateLimited.class)) {
            limiter.acquire(caller(request));
        }
        return true;
    }

    /** The profile the request is for, or the client's address when the path names none. */
    private static String caller(HttpServletRequest request) {
        if (request.getAttribute(HandlerMapping.URI_TEMPLATE_VARIABLES_ATTRIBUTE) instanceof Map<?, ?> variables) {
            for (var name : new String[] {"profileId", "id"}) {
                if (variables.get(name) instanceof String profile) {
                    return "profile:" + profile;
                }
            }
        }
        return "address:" + request.getRemoteAddr();
    }
}
