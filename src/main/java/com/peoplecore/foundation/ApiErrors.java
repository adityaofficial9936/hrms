package com.peoplecore.foundation;

import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.servlet.*;
import jakarta.servlet.http.*;
import java.io.IOException;
import java.net.URI;
import java.util.UUID;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.dao.*;
import org.springframework.http.*;
import org.springframework.stereotype.Component;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.filter.OncePerRequestFilter;
import org.springframework.web.server.ResponseStatusException;

@RestControllerAdvice
public class ApiErrors {

  static final String HEADER = "X-Request-ID";
  private final ObjectMapper mapper;

  public ApiErrors(ObjectMapper mapper) {
    this.mapper = mapper;
  }

  private ProblemDetail problem(
    HttpServletRequest request,
    int status,
    String detail
  ) {
    ProblemDetail p = ProblemDetail.forStatusAndDetail(
      HttpStatusCode.valueOf(status),
      detail
    );
    p.setInstance(URI.create(request.getRequestURI()));
    p.setProperty("requestId", request.getAttribute(HEADER));
    return p;
  }

  public void write(
    HttpServletRequest req,
    HttpServletResponse res,
    int status,
    String detail
  ) throws IOException {
    res.setStatus(status);
    res.setContentType(MediaType.APPLICATION_PROBLEM_JSON_VALUE);
    mapper.writeValue(res.getOutputStream(), problem(req, status, detail));
  }

  @ExceptionHandler(ResponseStatusException.class)
  ProblemDetail business(ResponseStatusException ex, HttpServletRequest req) {
    return problem(
      req,
      ex.getStatusCode().value(),
      ex.getReason() == null ? "Access denied" : ex.getReason()
    );
  }

  @ExceptionHandler({
    org.springframework.web.bind.MethodArgumentNotValidException.class,
    org.springframework.http.converter.HttpMessageNotReadableException.class,
    org.springframework.web.method.annotation.MethodArgumentTypeMismatchException.class,
  })
  ProblemDetail invalid(HttpServletRequest req) {
    return problem(req, 400, "Check the request fields and try again.");
  }

  @ExceptionHandler(
    org.springframework.web.multipart.MaxUploadSizeExceededException.class
  )
  ProblemDetail tooLarge(HttpServletRequest req) {
    return problem(req, 413, "Choose a file up to 5 MB.");
  }

  @ExceptionHandler(DataIntegrityViolationException.class)
  ProblemDetail duplicate(HttpServletRequest req) {
    return problem(req, 409, "Duplicate entry or invalid linked record.");
  }

  @ExceptionHandler({
    DataAccessResourceFailureException.class,
    org.springframework.transaction.CannotCreateTransactionException.class,
  })
  ProblemDetail unavailable(HttpServletRequest req) {
    return problem(req, 503, "Data service temporarily unavailable.");
  }
}

@Component
@Order(Ordered.HIGHEST_PRECEDENCE)
class RequestIdFilter extends OncePerRequestFilter {

  @Override
  protected void doFilterInternal(
    HttpServletRequest req,
    HttpServletResponse res,
    FilterChain chain
  ) throws ServletException, IOException {
    String id = UUID.randomUUID().toString();
    req.setAttribute(ApiErrors.HEADER, id);
    res.setHeader(ApiErrors.HEADER, id);
    try (var ignored = org.slf4j.MDC.putCloseable("requestId", id)) {
      chain.doFilter(req, res);
    }
  }
}
