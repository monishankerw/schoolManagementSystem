package com.school.exception;

import jakarta.servlet.http.HttpServletRequest;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.orm.ObjectOptimisticLockingFailureException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authorization.AuthorizationDeniedException;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.servlet.ModelAndView;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;
import org.springframework.web.servlet.resource.NoResourceFoundException;

/**
 * Converts exceptions into friendly pages. Business errors on a POST redirect back to the referring page with a
 * flash message; everything else renders an error view without leaking stack traces.
 */
@ControllerAdvice
public class GlobalExceptionHandler {

    private static final Logger log = LoggerFactory.getLogger(GlobalExceptionHandler.class);

    /** Upload larger than spring.servlet.multipart limits (raised before any controller runs). */
    @ExceptionHandler(org.springframework.web.multipart.MaxUploadSizeExceededException.class)
    public Object uploadTooLarge(org.springframework.web.multipart.MaxUploadSizeExceededException ex,
                                 HttpServletRequest request, RedirectAttributes redirect) {
        String message = "The file is too large. The maximum upload size is 5 MB.";
        if (request.getRequestURI().startsWith(request.getContextPath() + "/api/")) {
            return org.springframework.http.ResponseEntity.status(HttpStatus.PAYLOAD_TOO_LARGE)
                    .body(org.springframework.http.ProblemDetail.forStatusAndDetail(HttpStatus.PAYLOAD_TOO_LARGE, message));
        }
        return redirectBackOrError(message, request, redirect);
    }

    @ExceptionHandler(ResourceNotFoundException.class)
    public ModelAndView notFound(ResourceNotFoundException ex) {
        return error(HttpStatus.NOT_FOUND, "error/404", ex.getMessage());
    }

    @ExceptionHandler(NoResourceFoundException.class)
    public ModelAndView noResource(NoResourceFoundException ex) {
        return error(HttpStatus.NOT_FOUND, "error/404", "The page you requested does not exist.");
    }

    @ExceptionHandler({AccessDeniedException.class, AuthorizationDeniedException.class})
    public ModelAndView accessDenied(RuntimeException ex) {
        return error(HttpStatus.FORBIDDEN, "error/403", "You do not have permission to access this resource.");
    }

    @ExceptionHandler(RateLimitExceededException.class)
    public Object tooMany(RateLimitExceededException ex, HttpServletRequest request, RedirectAttributes redirect,
                          jakarta.servlet.http.HttpServletResponse response) {
        response.setHeader("Retry-After", String.valueOf(ex.getRetryAfterSeconds()));
        if ("POST".equalsIgnoreCase(request.getMethod()) && isSameOrigin(request.getHeader("Referer"), request)) {
            redirect.addFlashAttribute("errorMessage", ex.getMessage());
            return "redirect:" + request.getHeader("Referer");
        }
        return error(HttpStatus.TOO_MANY_REQUESTS, "error/error", ex.getMessage());
    }

    @ExceptionHandler(BusinessException.class)
    public Object business(BusinessException ex, HttpServletRequest request, RedirectAttributes redirect) {
        return redirectBackOrError(ex.getMessage(), request, redirect);
    }

    @ExceptionHandler(DataIntegrityViolationException.class)
    public Object integrity(DataIntegrityViolationException ex, HttpServletRequest request, RedirectAttributes redirect) {
        log.warn("Data integrity violation on {}: {}", request.getRequestURI(), ex.getMostSpecificCause().getMessage());
        return redirectBackOrError("The operation conflicts with existing data (duplicate value or record in use).",
                request, redirect);
    }

    @ExceptionHandler(ObjectOptimisticLockingFailureException.class)
    public Object optimisticLock(ObjectOptimisticLockingFailureException ex, HttpServletRequest request,
                                 RedirectAttributes redirect) {
        return redirectBackOrError("This record was changed by another user. Please reload and try again.",
                request, redirect);
    }

    @ExceptionHandler({MethodArgumentTypeMismatchException.class, MissingServletRequestParameterException.class,
            IllegalArgumentException.class})
    public ModelAndView badRequest(Exception ex) {
        return error(HttpStatus.BAD_REQUEST, "error/error", "Invalid request: " + ex.getMessage());
    }

    @ExceptionHandler(Exception.class)
    public ModelAndView unexpected(Exception ex, HttpServletRequest request) {
        log.error("Unexpected error on {} {}", request.getMethod(), request.getRequestURI(), ex);
        return error(HttpStatus.INTERNAL_SERVER_ERROR, "error/error",
                "Something went wrong. Please try again or contact the administrator.");
    }

    private Object redirectBackOrError(String message, HttpServletRequest request, RedirectAttributes redirect) {
        String referer = request.getHeader("Referer");
        if ("POST".equalsIgnoreCase(request.getMethod()) && isSameOrigin(referer, request)) {
            redirect.addFlashAttribute("errorMessage", message);
            return "redirect:" + referer;
        }
        return error(HttpStatus.UNPROCESSABLE_ENTITY, "error/error", message);
    }

    /** Only redirect back to our own pages, never to an attacker-supplied Referer host. */
    private boolean isSameOrigin(String referer, HttpServletRequest request) {
        if (referer == null) {
            return false;
        }
        try {
            java.net.URI uri = java.net.URI.create(referer);
            return uri.getHost() != null && uri.getHost().equalsIgnoreCase(request.getServerName());
        } catch (IllegalArgumentException e) {
            return false;
        }
    }

    private ModelAndView error(HttpStatus status, String view, String message) {
        ModelAndView mav = new ModelAndView(view);
        mav.setStatus(status);
        mav.addObject("status", status.value());
        mav.addObject("errorMessage", message);
        return mav;
    }
}
