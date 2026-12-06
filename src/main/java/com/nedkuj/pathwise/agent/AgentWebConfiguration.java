package com.nedkuj.pathwise.agent;

import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

@Configuration(proxyBeanMethods = false)
class AgentWebConfiguration implements WebMvcConfigurer {

    private final CoachRateLimitInterceptor rateLimit;

    AgentWebConfiguration(CoachRateLimitInterceptor rateLimit) {
        this.rateLimit = rateLimit;
    }

    @Override
    public void addInterceptors(InterceptorRegistry registry) {
        registry.addInterceptor(rateLimit);
    }
}
