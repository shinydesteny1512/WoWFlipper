package com.example.wowflipper.shared;

import lombok.Getter;

@Getter
public class ApplicationException extends RuntimeException {
  private final Code code;

  public ApplicationException(Code code, String message) {
    super(message);
    this.code = code;
  }

  public ApplicationException(Code code, String message, Throwable cause) {
    super(message, cause);
    this.code = code;
  }

    public enum Code {
    BAD_REQUEST,
    NOT_FOUND,
    CONFLICT,
    SERVICE_UNAVAILABLE,
    INVALID_DATA,
    INTERNAL_ERROR
  }
}
