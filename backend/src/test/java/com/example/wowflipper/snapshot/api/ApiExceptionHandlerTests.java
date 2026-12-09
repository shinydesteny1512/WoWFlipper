package com.example.wowflipper.snapshot.api;

import static org.junit.jupiter.api.Assertions.assertEquals;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import com.example.wowflipper.shared.ApplicationException;

class ApiExceptionHandlerTests {
  private final ApiExceptionHandler handler = new ApiExceptionHandler();

  @Test
  void mapsBadRequest() {
    assertProblem(ApplicationException.Code.BAD_REQUEST, HttpStatus.BAD_REQUEST, "Invalid request");
  }

  @Test
  void mapsNotFound() {
    assertProblem(ApplicationException.Code.NOT_FOUND, HttpStatus.NOT_FOUND, "Resource not found");
  }

  @Test
  void mapsConflict() {
    assertProblem(ApplicationException.Code.CONFLICT, HttpStatus.CONFLICT, "Request conflict");
  }

  @Test
  void mapsServiceUnavailable() {
    assertProblem(ApplicationException.Code.SERVICE_UNAVAILABLE, HttpStatus.SERVICE_UNAVAILABLE,
        "Service unavailable");
  }

  @Test
  void mapsInvalidData() {
    assertProblem(ApplicationException.Code.INVALID_DATA, HttpStatus.UNPROCESSABLE_CONTENT,
        "Invalid snapshot export");
  }

  @Test
  void mapsInternalError() {
    assertProblem(ApplicationException.Code.INTERNAL_ERROR, HttpStatus.INTERNAL_SERVER_ERROR,
        "Request could not be completed");
  }

  @Test
  void mapsIllegalArgumentToBadRequest() {
    // given
    IllegalArgumentException exception = new IllegalArgumentException("Invalid input");

    // when
    ProblemDetail problem = handler.handleInvalidArgument(exception);

    // then
    assertEquals(HttpStatus.BAD_REQUEST.value(), problem.getStatus());
    assertEquals("Invalid request", problem.getTitle());
    assertEquals("Invalid input", problem.getDetail());
  }

  private void assertProblem(ApplicationException.Code code, HttpStatus status, String title) {
    // given
    ApplicationException exception = new ApplicationException(code, "Failure detail");

    // when
    ProblemDetail problem = handler.handleApplicationException(exception);

    // then
    assertEquals(status.value(), problem.getStatus());
    assertEquals(title, problem.getTitle());
    assertEquals("Failure detail", problem.getDetail());
  }
}
