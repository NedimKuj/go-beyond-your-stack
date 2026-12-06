package com.nedkuj.pathwise.web;

import com.nedkuj.pathwise.agent.CoachRateLimitedException;
import com.nedkuj.pathwise.agent.DrillsDisabledException;
import com.nedkuj.pathwise.agent.GoalNotUnderstoodException;
import com.nedkuj.pathwise.agent.quiz.QuizNotFoundException;
import com.nedkuj.pathwise.agent.recovery.InvalidRecoveryException;
import com.nedkuj.pathwise.daily.RoutineNotStartedException;
import com.nedkuj.pathwise.goal.UnknownRoleException;
import com.nedkuj.pathwise.path.InvalidStepOrderException;
import com.nedkuj.pathwise.path.PrerequisitesNotDoneException;
import com.nedkuj.pathwise.path.StepNotFoundException;
import com.nedkuj.pathwise.profile.InvalidProfileException;
import com.nedkuj.pathwise.profile.ProfileNotFoundException;
import com.nedkuj.pathwise.skill.UnknownSkillException;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

/** Maps domain exceptions to RFC 9457 problem details. */
@RestControllerAdvice
class ApiExceptionHandler {

    @ExceptionHandler({
        ProfileNotFoundException.class,
        StepNotFoundException.class,
        RoutineNotStartedException.class,
        QuizNotFoundException.class
    })
    ProblemDetail notFound(RuntimeException e) {
        return problem(HttpStatus.NOT_FOUND, "Not found", e);
    }

    @ExceptionHandler(PrerequisitesNotDoneException.class)
    ProblemDetail conflict(RuntimeException e) {
        return problem(HttpStatus.CONFLICT, "Prerequisites not done", e);
    }

    @ExceptionHandler({
        UnknownSkillException.class,
        UnknownRoleException.class,
        InvalidProfileException.class,
        DrillsDisabledException.class
    })
    ProblemDetail badRequest(RuntimeException e) {
        return problem(HttpStatus.BAD_REQUEST, "Invalid request", e);
    }

    @ExceptionHandler(InvalidStepOrderException.class)
    ProblemDetail invalidOrder(InvalidStepOrderException e) {
        var problem = problem(HttpStatus.UNPROCESSABLE_CONTENT, "Invalid step order", e);
        problem.setProperty("problems", e.problems());
        return problem;
    }

    @ExceptionHandler(InvalidRecoveryException.class)
    ProblemDetail invalidRecovery(InvalidRecoveryException e) {
        var problem = problem(HttpStatus.UNPROCESSABLE_CONTENT, "Invalid recovery plan", e);
        problem.setProperty("problems", e.problems());
        return problem;
    }

    @ExceptionHandler(GoalNotUnderstoodException.class)
    ProblemDetail goalNotUnderstood(GoalNotUnderstoodException e) {
        var problem = problem(HttpStatus.UNPROCESSABLE_CONTENT, "Goal not understood", e);
        problem.setProperty("notices", e.notices());
        return problem;
    }

    /** A 429 with the {@code Retry-After} header, so a client knows when to ask the coach again. */
    @ExceptionHandler(CoachRateLimitedException.class)
    ResponseEntity<ProblemDetail> rateLimited(CoachRateLimitedException e) {
        var problem = problem(HttpStatus.TOO_MANY_REQUESTS, "Too many questions", e);
        problem.setProperty("retryAfterSeconds", e.retryAfterSeconds());
        return ResponseEntity.status(HttpStatus.TOO_MANY_REQUESTS)
                .header(HttpHeaders.RETRY_AFTER, Long.toString(e.retryAfterSeconds()))
                .body(problem);
    }

    private static ProblemDetail problem(HttpStatus status, String title, RuntimeException e) {
        var problem = ProblemDetail.forStatusAndDetail(status, e.getMessage());
        problem.setTitle(title);
        return problem;
    }
}
