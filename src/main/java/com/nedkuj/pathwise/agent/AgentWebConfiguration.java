package com.nedkuj.pathwise.agent;

import org.springframework.beans.factory.ObjectProvider;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

/**
 * Puts {@link CoachRateLimited} handlers behind {@link CoachRateLimiter}. MVC test slices load this
 * configuration without the limiter, so there it adds nothing.
 */
@Configuration(proxyBeanMethods = false)
class AgentWebConfiguration implements WebMvcConfigurer {

    private final ObjectProvider<CoachRateLimiter> limiter;

    AgentWebConfiguration(ObjectProvider<CoachRateLimiter> limiter) {
        this.limiter = limiter;
    }

    @Override
    public void addInterceptors(InterceptorRegistry registry) {
        limiter.ifAvailable(found -> registry.addInterceptor(new CoachRateLimitInterceptor(found)));
    }
}
