package com.nedkuj.pathwise.ui;

import com.nedkuj.pathwise.agent.AgentProperties;
import com.nedkuj.pathwise.agent.CoachRateLimitedException;
import com.nedkuj.pathwise.agent.FailureDrill;
import com.nedkuj.pathwise.profile.ProfileNotFoundException;
import com.nedkuj.pathwise.skill.Level;
import jakarta.servlet.http.HttpServletResponse;
import java.util.Arrays;
import java.util.List;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.servlet.ModelAndView;

/**
 * Model values every page needs, and HTML error pages for the web UI. Ordered before the API's
 * advice so that a missing profile renders a page here instead of problem JSON.
 */
@ControllerAdvice(basePackageClasses = UiAdvice.class)
@Order(Ordered.HIGHEST_PRECEDENCE)
class UiAdvice {

    private static final List<Level> LEARNABLE_LEVELS =
            Arrays.stream(Level.values()).filter(level -> level != Level.NONE).toList();

    private final List<FailureDrill> drills;

    UiAdvice(AgentProperties agent) {
        this.drills = agent.drills() ? List.of(FailureDrill.values()) : List.of();
    }

    /** Levels a person can pick or reach, from beginner to expert. */
    @ModelAttribute("levels")
    List<Level> levels() {
        return LEARNABLE_LEVELS;
    }

    /** Failure drills the AI coach card offers; empty unless drills are on (the demo profile). */
    @ModelAttribute("drills")
    List<FailureDrill> drills() {
        return drills;
    }

    /**
     * Too many coach questions from one profile. The page says when to ask again; htmx gets the same
     * status and header, and its error handler shows a retry card in place of the coach's answer.
     */
    @ExceptionHandler(CoachRateLimitedException.class)
    ModelAndView rateLimited(CoachRateLimitedException e, HttpServletResponse response) {
        response.setHeader(HttpHeaders.RETRY_AFTER, Long.toString(e.retryAfterSeconds()));
        var view = new ModelAndView("rate-limited", HttpStatus.TOO_MANY_REQUESTS);
        view.addObject("message", e.getMessage());
        view.addObject("levels", LEARNABLE_LEVELS);
        return view;
    }

    @ExceptionHandler(ProfileNotFoundException.class)
    ModelAndView profileNotFound(ProfileNotFoundException e) {
        var view = new ModelAndView("not-found", HttpStatus.NOT_FOUND);
        view.addObject("message", e.getMessage());
        view.addObject("levels", LEARNABLE_LEVELS);
        return view;
    }
}
