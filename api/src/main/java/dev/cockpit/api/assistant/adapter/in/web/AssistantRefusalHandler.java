package dev.cockpit.api.assistant.adapter.in.web;

import dev.cockpit.api.assistant.application.port.AssistantDisabledException;
import dev.cockpit.api.assistant.application.port.DailyLimitReachedException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

@RestControllerAdvice(assignableTypes = {AskController.class, CaptureController.class})
class AssistantRefusalHandler {

    @ExceptionHandler
    ProblemDetail disabled(AssistantDisabledException e) {
        return ProblemDetail.forStatusAndDetail(HttpStatus.SERVICE_UNAVAILABLE, e.getMessage());
    }

    @ExceptionHandler
    ProblemDetail tooManyCalls(DailyLimitReachedException e) {
        return ProblemDetail.forStatusAndDetail(HttpStatus.TOO_MANY_REQUESTS, e.getMessage());
    }
}
