package com.nedkuj.pathwise.web;

import com.nedkuj.pathwise.goal.UnknownRoleException;
import com.nedkuj.pathwise.profile.InvalidProfileException;
import com.nedkuj.pathwise.profile.ProfileNotFoundException;
import com.nedkuj.pathwise.skill.UnknownSkillException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

/** Maps domain exceptions to RFC 9457 problem details. */
@RestControllerAdvice
class ApiExceptionHandler {

    @ExceptionHandler(ProfileNotFoundException.class)
    ProblemDetail notFound(RuntimeException e) {
        return problem(HttpStatus.NOT_FOUND, "Not found", e);
    }

    @ExceptionHandler({UnknownSkillException.class, UnknownRoleException.class, InvalidProfileException.class})
    ProblemDetail badRequest(RuntimeException e) {
        return problem(HttpStatus.BAD_REQUEST, "Invalid request", e);
    }

    static ProblemDetail problem(HttpStatus status, String title, RuntimeException e) {
        var problem = ProblemDetail.forStatusAndDetail(status, e.getMessage());
        problem.setTitle(title);
        return problem;
    }
}
